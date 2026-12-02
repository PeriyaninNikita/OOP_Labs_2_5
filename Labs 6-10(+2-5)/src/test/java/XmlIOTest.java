import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import javax.swing.table.DefaultTableModel;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

/** Модульные тесты {@link XmlIO}: запись и чтение XML, реакция на некорректные файлы и данные. */
public class XmlIOTest {
    private DefaultTableModel model;
    private File dir;

    private static DefaultTableModel newModel() {
        return new DefaultTableModel(new Object[]{"Автор", "Книга", "Год издания", "Наличие"}, 0);
    }

    private File write(String name, String content) throws IOException {
        File f = new File(dir, name);
        Files.write(f.toPath(), content.getBytes(StandardCharsets.UTF_8));
        return f;
    }

    @Before
    public void setUp() throws IOException {
        model = newModel();
        dir = Files.createTempDirectory("xmlio").toFile();
    }

    @After
    public void tearDown() {
        File[] files = dir.listFiles();
        if (files != null) for (File f : files) f.delete();
        dir.delete();
    }

    /** Данные, записанные в XML, читаются обратно без изменений (включая кириллицу). */
    @Test
    public void testRoundTrip() throws Exception {
        model.addRow(new Object[]{"Александр Дюма", "Три мушкетёра", "1844", "Есть"});
        model.addRow(new Object[]{"Михаил Булгаков", "Мастер и Маргарита", "1967", "Нет"});
        File f = new File(dir, "books.xml");
        XmlIO.save(f, model);

        DefaultTableModel loaded = newModel();
        XmlIO.load(f, loaded);
        Assert.assertEquals(2, loaded.getRowCount());
        Assert.assertEquals("Три мушкетёра", loaded.getValueAt(0, 1));
        Assert.assertEquals("1967", loaded.getValueAt(1, 2));
        Assert.assertEquals("Нет", loaded.getValueAt(1, 3));
    }

    /** Пустая таблица даёт корректный XML без элементов book. */
    @Test
    public void testSaveEmptyTable() throws Exception {
        File f = new File(dir, "empty.xml");
        XmlIO.save(f, model);
        DefaultTableModel loaded = newModel();
        loaded.addRow(new Object[]{"А", "Б", "2000", "Есть"});
        XmlIO.load(f, loaded);
        Assert.assertEquals(0, loaded.getRowCount());
    }

    /** Загрузка полностью заменяет прежнее содержимое таблицы. */
    @Test
    public void testLoadReplacesContent() throws Exception {
        File f = write("one.xml", "<booklist><book author=\"А\" title=\"Б\" year=\"2001\" have=\"Есть\"/></booklist>");
        model.addRow(new Object[]{"Старый", "Старая", "1990", "Нет"});
        XmlIO.load(f, model);
        Assert.assertEquals(1, model.getRowCount());
        Assert.assertEquals("А", model.getValueAt(0, 0));
    }

    @Test(expected = FileNotFoundException.class)
    public void testLoadMissingFile() throws Exception {
        XmlIO.load(new File(dir, "нет-такого.xml"), model);
    }

    /** Файл, не являющийся XML, даёт LibraryException. */
    @Test(expected = LibraryException.class)
    public void testLoadNotXml() throws Exception {
        XmlIO.load(write("bad.xml", "это не xml"), model);
    }

    @Test(expected = LibraryException.class)
    public void testLoadWrongRoot() throws Exception {
        XmlIO.load(write("root.xml", "<library/>"), model);
    }

    @Test(expected = LibraryException.class)
    public void testLoadMissingAttribute() throws Exception {
        XmlIO.load(write("attr.xml", "<booklist><book author=\"А\" title=\"Б\" year=\"2000\"/></booklist>"), model);
    }

    /** Некорректное значение (год) в файле — LibraryException, а таблица остаётся прежней. */
    @Test
    public void testLoadInvalidDataKeepsModel() throws Exception {
        model.addRow(new Object[]{"Старый", "Старая", "1990", "Нет"});
        File f = write("year.xml", "<booklist><book author=\"А\" title=\"Б\" year=\"20x0\" have=\"Есть\"/></booklist>");
        try {
            XmlIO.load(f, model);
            Assert.fail("Ожидалось LibraryException");
        } catch (LibraryException ex) {
            Assert.assertTrue(ex.getMessage().contains("№1"));
        }
        Assert.assertEquals(1, model.getRowCount());
        Assert.assertEquals("Старый", model.getValueAt(0, 0));
    }

    /** Некорректная строка таблицы не записывается, существующий файл не портится. */
    @Test
    public void testSaveInvalidRowKeepsFile() throws Exception {
        File f = write("keep.xml", "<booklist/>");
        long size = f.length();
        model.addRow(new Object[]{"А", "Б", "ошибка", "Есть"});
        try {
            XmlIO.save(f, model);
            Assert.fail("Ожидалось LibraryException");
        } catch (LibraryException ex) {
            Assert.assertTrue(ex.getMessage().contains("Строка таблицы 1"));
        }
        Assert.assertEquals(size, f.length());
    }

    /** Специальные символы XML корректно экранируются. */
    @Test
    public void testSpecialCharacters() throws Exception {
        model.addRow(new Object[]{"Автор & Ко", "\"Война\" <и> мир", "1869", "Есть"});
        File f = new File(dir, "special.xml");
        XmlIO.save(f, model);
        DefaultTableModel loaded = newModel();
        XmlIO.load(f, loaded);
        Assert.assertEquals("Автор & Ко", loaded.getValueAt(0, 0));
        Assert.assertEquals("\"Война\" <и> мир", loaded.getValueAt(0, 1));
    }
}
