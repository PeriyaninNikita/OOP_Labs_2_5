import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import javax.swing.table.DefaultTableModel;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

/** Модульные тесты {@link LibraryIO}: текстовый формат с разделителем «|». */
public class LibraryIOTest {
    private File file;

    private static DefaultTableModel newModel() {
        return new DefaultTableModel(new Object[]{"Автор", "Книга", "Год издания", "Наличие"}, 0);
    }

    private void write(String content) throws IOException {
        Files.write(file.toPath(), content.getBytes(StandardCharsets.UTF_8));
    }

    @Before
    public void setUp() throws IOException { file = File.createTempFile("library", ".txt"); }

    @After
    public void tearDown() { file.delete(); }

    /** Сохранение и повторная загрузка возвращают те же данные. */
    @Test
    public void testRoundTrip() throws Exception {
        DefaultTableModel m = newModel();
        m.addRow(new Object[]{"Алексей Толстой", "Анна Каренина", "1877", "Нет"});
        LibraryIO.save(file, m);
        DefaultTableModel loaded = newModel();
        LibraryIO.load(file, loaded);
        Assert.assertEquals(1, loaded.getRowCount());
        Assert.assertEquals("Анна Каренина", loaded.getValueAt(0, 1));
    }

    /** Пустые строки в файле пропускаются. */
    @Test
    public void testSkipsBlankLines() throws Exception {
        write("А|Б|2000|Есть\n\n   \nВ|Г|2001|Нет\n");
        DefaultTableModel m = newModel();
        LibraryIO.load(file, m);
        Assert.assertEquals(2, m.getRowCount());
    }

    /** Неверное число полей — LibraryException с номером строки. */
    @Test
    public void testWrongFieldCount() throws Exception {
        write("А|Б|2000|Есть\nА|Б|2000\n");
        try {
            LibraryIO.load(file, newModel());
            Assert.fail("Ожидалось LibraryException");
        } catch (LibraryException ex) {
            Assert.assertTrue(ex.getMessage().contains("Строка 2"));
        }
    }

    @Test(expected = LibraryException.class)
    public void testInvalidYearInFile() throws Exception {
        write("А|Б|abcd|Есть\n");
        LibraryIO.load(file, newModel());
    }

    /** Поле с символом «|» нельзя сохранить в этом формате. */
    @Test(expected = IOException.class)
    public void testSaveFieldWithSeparator() throws Exception {
        DefaultTableModel m = newModel();
        m.addRow(new Object[]{"А|Б", "Название", "2000", "Есть"});
        LibraryIO.save(file, m);
    }
}
