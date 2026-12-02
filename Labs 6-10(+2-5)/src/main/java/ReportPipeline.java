import java.io.File;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import org.apache.log4j.Logger;

/**
 * Конвейер из трёх параллельных потоков (лабораторная работа № 8).
 * <ol>
 *   <li>Поток 1 загружает данные из XML-файла в экранную форму;</li>
 *   <li>Поток 2 редактирует данные и формирует XML-файл для отчёта — только после потока 1;</li>
 *   <li>Поток 3 строит отчёт в HTML — только после того, как поток 2 закончил запись XML.</li>
 * </ol>
 * Порядок обеспечивается монитором {@code monitor} и методами wait()/notifyAll():
 * потоки запускаются одновременно, но потоки 2 и 3 ждут нужной стадии, не расходуя процессорное время.
 */
public class ReportPipeline {
    /** Имя потока выводится в журнал (шаблон %t), поэтому видно, какой поток что делает. */
    private static final Logger log = Logger.getLogger(ReportPipeline.class);
    private static final int FAILED = -1;
    private static final int START = 0;
    private static final int LOADED = 1;
    private static final int XML_READY = 2;
    private static final int DONE = 3;

    /** Монитор (mutex), под которым меняется и проверяется стадия конвейера. */
    private final Object monitor = new Object();
    private int stage = START;
    private boolean finished;

    private final DefaultTableModel model;
    private final File source;
    private final File reportXml;
    private final String template;
    private final File htmlOut;
    private final Consumer<String> onFinish;

    /** Действие, которое может бросить исключение и выполняется в потоке обработки событий Swing. */
    private interface EdtTask { void run() throws Exception; }

    /**
     * @param model     модель таблицы экранной формы
     * @param source    исходный XML-файл с данными
     * @param reportXml XML-файл для отчёта, который формирует поток 2
     * @param template  jrxml-шаблон HTML-отчёта
     * @param htmlOut   итоговый HTML-файл
     * @param onFinish  вызывается в потоке Swing по окончании: {@code null} — успех, иначе текст ошибки
     */
    public ReportPipeline(DefaultTableModel model, File source, File reportXml, String template,
                          File htmlOut, Consumer<String> onFinish) {
        this.model = model;
        this.source = source;
        this.reportXml = reportXml;
        this.template = template;
        this.htmlOut = htmlOut;
        this.onFinish = onFinish;
    }

    /** Запускает три потока. Потоки стартуют в обратном порядке, чтобы показать, что ожидание работает. */
    public void start() {
        Thread loader = new Thread(this::loadData, "Поток-1 (загрузка)");
        Thread editor = new Thread(this::editData, "Поток-2 (правка и XML)");
        Thread reporter = new Thread(this::makeReport, "Поток-3 (HTML-отчёт)");
        reporter.start();
        editor.start();
        loader.start();
    }

    /** Поток 1: загрузка данных из XML-файла в таблицу. */
    private void loadData() {
        log.debug("Загрузка данных: старт");
        try {
            runOnEdt(() -> XmlIO.load(source, model));
            advance(LOADED);
        } catch (Exception e) {
            fail("Загрузка данных: " + e.getMessage());
        }
    }

    /** Поток 2: ждёт загрузки, редактирует данные и записывает XML-файл для отчёта. */
    private void editData() {
        log.debug("Правка данных: старт");
        if (!awaitStage(LOADED)) return;
        try {
            runOnEdt(this::editModel);
            runOnEdt(() -> XmlIO.save(reportXml, model));
            advance(XML_READY);
        } catch (Exception e) {
            fail("Редактирование данных: " + e.getMessage());
        }
    }

    /** Поток 3: ждёт готовый XML-файл и строит HTML-отчёт. */
    private void makeReport() {
        log.debug("Построение отчёта: старт");
        if (!awaitStage(XML_READY)) return;
        try {
            ReportBuilder.print(reportXml.getPath(), "/booklist/book", template, htmlOut.getPath());
            advance(DONE);
            finish(null);
        } catch (LibraryException | NoClassDefFoundError e) {
            fail("Построение отчёта: " + e.getMessage());
        }
    }

    /** Редактирование: добавляет книгу, если её ещё нет в списке (выполняется в потоке Swing). */
    private void editModel() {
        for (int r = 0; r < model.getRowCount(); r++)
            if ("Преступление и наказание".equals(model.getValueAt(r, 1))) {
                log.debug("Книга уже есть в списке, правка не нужна");
                return;
            }
        log.info("Правка данных: добавлена книга «Преступление и наказание»");
        model.addRow(new Book("Фёдор Достоевский", "Преступление и наказание", "1866", "Есть").toRow());
    }

    /** Переводит конвейер на следующую стадию и будит ожидающие потоки. */
    private void advance(int newStage) {
        synchronized (monitor) {
            if (stage == FAILED) return;
            stage = newStage;
            log.info("Достигнута стадия " + newStage);
            monitor.notifyAll();
        }
    }

    /** Останавливает конвейер с ошибкой; ожидающие потоки просыпаются и завершаются. */
    private void fail(String message) {
        synchronized (monitor) {
            if (stage != FAILED) {
                stage = FAILED;
                log.warn("Конвейер остановлен: " + message);
                monitor.notifyAll();
            }
        }
        finish(message);
    }

    /**
     * Блокирует поток, пока конвейер не дойдёт до нужной стадии.
     *
     * @return {@code true}, если стадия достигнута; {@code false}, если конвейер остановлен ошибкой
     */
    private boolean awaitStage(int needed) {
        synchronized (monitor) {
            if (stage != FAILED && stage < needed) log.debug("Ожидание стадии " + needed);
            while (stage != FAILED && stage < needed) {
                try {
                    monitor.wait();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    fail("Поток прерван");
                    return false;
                }
            }
            return stage != FAILED;
        }
    }

    /** Сообщает о завершении (один раз) в потоке Swing. */
    private void finish(String error) {
        synchronized (monitor) {
            if (finished) return;
            finished = true;
        }
        SwingUtilities.invokeLater(() -> onFinish.accept(error));
    }

    private static void runOnEdt(EdtTask task) throws Exception {
        final Exception[] problem = new Exception[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                task.run();
            } catch (Exception e) {
                problem[0] = e;
            }
        });
        if (problem[0] != null) throw problem[0];
    }
}
