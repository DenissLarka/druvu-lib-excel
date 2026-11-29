package com.druvu.excel.reader;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.testng.annotations.Test;

/**
 * Files saved by the spreadsheet programs themselves, with every value typed in by hand: Excel for Mac, and Numbers
 * exporting to Excel. Both hold the same three expenses, with a blank row before the last one.
 */
public class RealAppFilesTest {

    private static final Path EXCEL_FOR_MAC = Path.of("src", "test", "resources", "real-apps", "excel-for-mac.xlsx");
    private static final Path NUMBERS_EXPORT = Path.of("src", "test", "resources", "real-apps", "numbers-export.xlsx");

    record Expense(
            LocalDate date,
            String description,
            BigDecimal amount,
            long count,
            boolean paid,
            LocalDateTime booked,
            BigDecimal total) {}

    @Test
    public void readsWhatWasTypedIntoExcel() {
        List<Expense> expenses = ExcelReader.read(EXCEL_FOR_MAC)
                .sheet("Expenses")
                .rows(row -> new Expense(
                        row.date("Date"),
                        row.text("Description"),
                        row.decimal("Amount"),
                        row.integer("Count"),
                        row.bool("Paid"),
                        row.timestamp("Booked"),
                        row.decimal("Total")));

        assertThat(expenses)
                .containsExactly(
                        new Expense(
                                LocalDate.of(2026, 9, 30),
                                "Groceries",
                                new BigDecimal("1234.5"),
                                3,
                                true,
                                LocalDateTime.of(2026, 9, 30, 14, 5),
                                new BigDecimal("3703.5")),
                        new Expense(
                                LocalDate.of(2026, 10, 15),
                                "Café Zürich",
                                new BigDecimal("-12.5"),
                                1,
                                false,
                                LocalDateTime.of(2026, 10, 15, 8, 0),
                                new BigDecimal("-12.5")),
                        // Total is the formula 0.1 * 3: Excel saved 0.30000000000000004 and shows 0.3
                        new Expense(
                                LocalDate.of(2026, 10, 31),
                                "Books & \"paper\"",
                                new BigDecimal("0.1"),
                                3,
                                true,
                                LocalDateTime.of(2026, 10, 31, 23, 59, 59),
                                new BigDecimal("0.3")));
    }

    @Test
    public void leavesOutExcelsBlankRowAndKeepsItsRowNumbers() {
        // row 4 is blank but for the text format of its Note cell
        assertThat(ExcelReader.read(EXCEL_FOR_MAC).sheet("Expenses").rows(Row::number))
                .containsExactly(2, 3, 5);
    }

    @Test
    public void readsANumberTypedIntoATextCellBothWays() {
        Row first = ExcelReader.read(EXCEL_FOR_MAC).sheet("Expenses").rows().getFirst();

        assertThat(first.text("Note")).isEqualTo("1001");
        assertThat(first.integer("Note")).isEqualTo(1001);
    }

    @Test
    public void takesAFormattedCellWithNothingInItAsEmpty() {
        Row second = ExcelReader.read(EXCEL_FOR_MAC).sheet("Expenses").rows().get(1);

        assertThat(second.isEmpty("Note")).isTrue();
    }

    @Test
    public void listsExcelsSheetsAndReadsTheSecond() {
        ExcelFile file = ExcelReader.read(EXCEL_FOR_MAC);

        assertThat(file.sheetNames()).containsExactly("Expenses", "Notes");
        assertThat(file.sheet("Notes").rows(row -> row.text("Key") + "=" + row.text("Value")))
                .containsExactly("currency=CHF");
    }

    @Test
    public void aNumbersExportStartsWithItsSummarySheet() {
        assertThat(ExcelReader.read(NUMBERS_EXPORT).sheetNames())
                .containsExactly("Export Summary", "Expenses", "Notes");
    }

    @Test
    public void aNumbersExportHasTheTableNameAboveTheHeaders() {
        // Numbers writes the table's name, "Table 1", into row 1 unless the name is hidden before the export
        Row first = ExcelReader.read(NUMBERS_EXPORT).sheet("Expenses").rows().getFirst();

        assertThatThrownBy(() -> first.date("Date"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("sheet 'Expenses' has no header 'Date' - its headers: Table 1");
    }
}
