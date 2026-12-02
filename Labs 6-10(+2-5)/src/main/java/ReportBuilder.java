import java.util.HashMap;
import net.sf.jasperreports.engine.JRDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRXmlDataSource;
import net.sf.jasperreports.engine.export.HtmlExporter;
import net.sf.jasperreports.export.SimpleExporterInput;
import net.sf.jasperreports.export.SimpleHtmlExporterOutput;
import org.apache.log4j.Logger;

/**
 * Построение отчётов по XML-файлу со списком книг с помощью JasperReports 6.x.
 * Формат результата выбирается по расширению файла: {@code .pdf} или HTML.
 */
public final class ReportBuilder {
    private static final Logger log = Logger.getLogger(ReportBuilder.class);

    private ReportBuilder() {}

    /**
     * Формирует отчёт по шаблону и сохраняет его в файл.
     *
     * @param datasource имя XML-файла с данными
     * @param xpath      XPath-запрос к узлам с данными (например, {@code /booklist/book})
     * @param template   имя jrxml-файла шаблона
     * @param resultpath имя файла отчёта (.pdf — PDF, иначе HTML)
     * @throws LibraryException ошибка компиляции шаблона, чтения данных или экспорта
     */
    public static void print(String datasource, String xpath, String template, String resultpath)
            throws LibraryException {
        try {
            log.info("Отчёт: данные " + datasource + ", шаблон " + template + ", результат " + resultpath);
            // Источник XML-данных
            JRDataSource ds = new JRXmlDataSource(datasource, xpath);
            // Компиляция шаблона jrxml
            JasperReport jasperReport = JasperCompileManager.compileReport(template);
            // Заполнение отчёта данными
            JasperPrint print = JasperFillManager.fillReport(jasperReport, new HashMap<String, Object>(), ds);
            if (resultpath.toLowerCase().endsWith(".pdf")) {
                JasperExportManager.exportReportToPdfFile(print, resultpath);
            } else {
                HtmlExporter exporter = new HtmlExporter();
                exporter.setExporterInput(new SimpleExporterInput(print));
                exporter.setExporterOutput(new SimpleHtmlExporterOutput(resultpath, "UTF-8"));
                exporter.exportReport();
            }
            log.debug("Отчёт экспортирован: " + resultpath);
        } catch (JRException e) {
            log.error("Ошибка JasperReports при построении отчёта " + resultpath, e);
            throw new LibraryException("Ошибка построения отчёта: " + e.getMessage(), e);
        }
    }
}
