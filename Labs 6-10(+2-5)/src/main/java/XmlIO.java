import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import javax.swing.table.DefaultTableModel;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.apache.log4j.Logger;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Загрузка и сохранение списка книг в XML-файле (DOM).
 * <p>Формат файла:</p>
 * <pre>
 * &lt;booklist&gt;
 *   &lt;book author="..." title="..." year="1844" have="Есть"/&gt;
 * &lt;/booklist&gt;
 * </pre>
 */
public final class XmlIO {
    private static final Logger log = Logger.getLogger(XmlIO.class);
    /** Имя корневого элемента. */
    public static final String ROOT = "booklist";
    /** Имя элемента-книги. */
    public static final String ITEM = "book";
    /** Атрибуты элемента book в порядке столбцов таблицы (автор, название, год, наличие). */
    private static final String[] ATTRS = {"author", "title", "year", "have"};

    private XmlIO() {}

    /**
     * Сохраняет таблицу в XML-файл. Перед записью каждая строка проверяется классом {@link Book};
     * если в таблице есть некорректная строка, файл не изменяется.
     *
     * @param file  файл назначения
     * @param model модель таблицы с данными о книгах
     * @throws IOException      ошибка записи файла
     * @throws LibraryException некорректные данные в таблице или ошибка построения XML
     */
    public static void save(File file, DefaultTableModel model) throws IOException, LibraryException {
        log.debug("Запись XML: " + file + ", строк: " + model.getRowCount());
        try {
            DocumentBuilder builder = DocumentBuilderFactory.newInstance().newDocumentBuilder();
            Document doc = builder.newDocument();
            Element root = doc.createElement(ROOT);
            doc.appendChild(root);
            for (int r = 0; r < model.getRowCount(); r++) {
                Book book;
                try {
                    book = new Book(cell(model, r, 0), cell(model, r, 1), cell(model, r, 2), cell(model, r, 3));
                } catch (IllegalArgumentException ex) {
                    throw new LibraryException("Строка таблицы " + (r + 1) + ": " + ex.getMessage());
                }
                Element el = doc.createElement(ITEM);
                String[] row = book.toRow();
                for (int c = 0; c < ATTRS.length; c++) el.setAttribute(ATTRS[c], row[c]);
                root.appendChild(el);
            }
            Transformer trans = TransformerFactory.newInstance().newTransformer();
            trans.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            trans.setOutputProperty(OutputKeys.INDENT, "yes");
            trans.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
            try (OutputStream out = new FileOutputStream(file)) {
                trans.transform(new DOMSource(doc), new StreamResult(out));
                log.info("XML записан: " + file.getName());
            }
        } catch (ParserConfigurationException | TransformerException ex) {
            throw new LibraryException("Ошибка формирования XML: " + ex.getMessage(), ex);
        }
    }

    /**
     * Загружает список книг из XML-файла и заменяет содержимое модели.
     * Модель изменяется только если весь файл прочитан и проверен без ошибок.
     *
     * @param file  XML-файл
     * @param model модель таблицы
     * @throws IOException      файл не найден или не читается
     * @throws LibraryException файл не является корректным XML или содержит некорректные данные
     */
    public static void load(File file, DefaultTableModel model) throws IOException, LibraryException {
        log.debug("Чтение XML: " + file);
        Document doc;
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            try {
                factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            } catch (ParserConfigurationException ignored) {
                // парсер не поддерживает эту опцию — продолжаем без нее
            }
            doc = factory.newDocumentBuilder().parse(file);
            doc.getDocumentElement().normalize();
        } catch (ParserConfigurationException ex) {
            throw new LibraryException("Ошибка создания XML-парсера: " + ex.getMessage(), ex);
        } catch (SAXException ex) {
            log.warn("Некорректный XML-файл " + file, ex);
            throw new LibraryException("файл не является корректным XML (" + ex.getMessage() + ")", ex);
        }
        if (!ROOT.equals(doc.getDocumentElement().getNodeName()))
            throw new LibraryException("корневой элемент должен называться <" + ROOT + ">.");

        NodeList nodes = doc.getElementsByTagName(ITEM);
        List<Object[]> rows = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            NamedNodeMap attrs = nodes.item(i).getAttributes();
            String[] v = new String[ATTRS.length];
            for (int c = 0; c < ATTRS.length; c++) {
                Node a = attrs.getNamedItem(ATTRS[c]);
                if (a == null)
                    throw new LibraryException("элемент <" + ITEM + "> №" + (i + 1) + ": нет атрибута «" + ATTRS[c] + "».");
                v[c] = a.getNodeValue();
            }
            try {
                rows.add(new Book(v[0], v[1], v[2], v[3]).toRow());
            } catch (IllegalArgumentException ex) {
                throw new LibraryException("элемент <" + ITEM + "> №" + (i + 1) + ": " + ex.getMessage());
            }
        }
        model.setRowCount(0);
        for (Object[] row : rows) model.addRow(row);
        log.info("XML прочитан: " + file.getName() + ", записей: " + rows.size());
    }

    private static String cell(DefaultTableModel model, int row, int col) {
        Object v = model.getValueAt(row, col);
        return v == null ? null : v.toString();
    }
}
