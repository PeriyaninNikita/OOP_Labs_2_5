import org.junit.Assert;
import org.junit.Test;

/** Модульные тесты класса {@link Book}: проверка конструктора, очистки пробелов и валидации полей. */
public class BookTest {

    /** Корректные данные сохраняются как есть. */
    @Test
    public void testValidBook() {
        Book b = new Book("Александр Дюма", "Три мушкетёра", "1844", "Есть");
        Assert.assertEquals("Александр Дюма", b.getAuthor());
        Assert.assertEquals("Три мушкетёра", b.getTitle());
        Assert.assertEquals("1844", b.getYear());
        Assert.assertEquals("Есть", b.getAvailability());
    }

    /** Пробелы по краям значений обрезаются. */
    @Test
    public void testTrim() {
        Book b = new Book("  Автор ", " Название  ", " 2000 ", " Нет ");
        Assert.assertEquals("Автор", b.getAuthor());
        Assert.assertEquals("Название", b.getTitle());
        Assert.assertEquals("2000", b.getYear());
        Assert.assertEquals("Нет", b.getAvailability());
    }

    /** Регистр в поле «Наличие» не важен. */
    @Test
    public void testAvailabilityIgnoresCase() {
        Assert.assertEquals("есть", new Book("А", "Б", "2000", "есть").getAvailability());
        Assert.assertEquals("НЕТ", new Book("А", "Б", "2000", "НЕТ").getAvailability());
    }

    /** Метод toRow возвращает поля в порядке столбцов таблицы. */
    @Test
    public void testToRow() {
        Assert.assertArrayEquals(new String[]{"А", "Б", "1999", "Есть"}, new Book("А", "Б", "1999", "Есть").toRow());
    }

    @Test(expected = IllegalArgumentException.class)
    public void testEmptyAuthor() { new Book("", "Б", "2000", "Есть"); }

    @Test(expected = IllegalArgumentException.class)
    public void testBlankTitle() { new Book("А", "   ", "2000", "Есть"); }

    @Test(expected = IllegalArgumentException.class)
    public void testNullYear() { new Book("А", "Б", null, "Есть"); }

    /** Год из трёх цифр недопустим. */
    @Test(expected = IllegalArgumentException.class)
    public void testYearTooShort() { new Book("А", "Б", "199", "Есть"); }

    /** Год из пяти цифр недопустим. */
    @Test(expected = IllegalArgumentException.class)
    public void testYearTooLong() { new Book("А", "Б", "19999", "Есть"); }

    /** Год с нецифровыми символами недопустим. */
    @Test(expected = IllegalArgumentException.class)
    public void testYearNotDigits() { new Book("А", "Б", "19a5", "Есть"); }

    /** В поле «Наличие» допустимы только «Есть» и «Нет». */
    @Test(expected = IllegalArgumentException.class)
    public void testBadAvailability() { new Book("А", "Б", "2000", "Возможно"); }

    /** Сообщение об ошибке называет проблемное поле. */
    @Test
    public void testErrorMessageMentionsField() {
        try {
            new Book("", "Б", "2000", "Есть");
            Assert.fail("Ожидалось исключение");
        } catch (IllegalArgumentException ex) {
            Assert.assertTrue(ex.getMessage().contains("Автор"));
        }
    }

    /** Сеттер тоже проверяет значение, и при ошибке старое значение не теряется. */
    @Test
    public void testSetterKeepsOldValueOnError() {
        Book b = new Book("А", "Б", "2000", "Есть");
        try {
            b.setYear("abcd");
            Assert.fail("Ожидалось исключение");
        } catch (IllegalArgumentException ex) {
            Assert.assertEquals("2000", b.getYear());
        }
    }
}
