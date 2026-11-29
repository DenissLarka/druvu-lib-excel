# druvu-lib-excel

[![CI](https://github.com/DenissLarka/druvu-lib-excel/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/DenissLarka/druvu-lib-excel/actions/workflows/ci.yml)
[![Writer on Maven Central](https://img.shields.io/maven-central/v/com.druvu/druvu-lib-excel-writer.svg?label=writer)](https://central.sonatype.com/artifact/com.druvu/druvu-lib-excel-writer)
[![Reader on Maven Central](https://img.shields.io/maven-central/v/com.druvu/druvu-lib-excel-reader.svg?label=reader)](https://central.sonatype.com/artifact/com.druvu/druvu-lib-excel-reader)
![Java](https://img.shields.io/badge/Java-25-blue)
[![License](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE)

A Java library for Excel files (`.xlsx`), in two parts. Take one, or both.

- **The writer.** You describe a sheet in one place - its rows, and for each column a header and the value to
  show - and get a file that opens in Excel looking finished: bold header that stays in view, filters, fitted
  column widths, dates that are dates, money that is money.
- **The reader.** You name a sheet and read its rows by their headers, each value as the Java type you ask
  for. A value is converted only where no guess is involved; anything else is refused with a message that
  names the cell.

Use version 2.0.0 or newer. Part of [druvu.com](https://druvu.com).

## Quick start: write a file

Save this as `Report.java` and run `jbang Report.java`. [JBang](https://www.jbang.dev) fetches Java 25
and the library from Maven Central by itself - there is nothing else to install or configure.

```java
///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 25
//DEPS com.druvu:druvu-lib-excel-writer:2.0.0

import com.druvu.excel.writer.Excel;
import com.druvu.excel.writer.Fill;
import com.druvu.excel.writer.Style;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

public class Report {

    record Invoice(String number, String customer, LocalDate due, BigDecimal amount, boolean paid) {}

    public static void main(String[] args) throws Exception {
        List<Invoice> invoices = List.of(
                new Invoice("2026-041", "Familie Keller", LocalDate.of(2026, 9, 30), new BigDecimal("1840.50"), true),
                new Invoice("2026-042", "Atelier Nord", LocalDate.of(2026, 10, 15), new BigDecimal("620.00"), false),
                new Invoice("2026-043", "Praxis Weber", LocalDate.of(2026, 10, 31), new BigDecimal("2315.75"), false));

        Excel.sheet("Invoices", invoices)
                .column("Number", Invoice::number)
                .column("Customer", Invoice::customer)
                .column("Due", Invoice::due)
                .column("Amount", invoice -> invoice.paid() ? Style.MONEY : Style.MONEY.withFill(Fill.ORANGE), Invoice::amount)
                .column("Paid", Invoice::paid)
                .save(Path.of("invoices.xlsx"));

        System.out.println("invoices.xlsx written - open it in Excel.");
    }
}
```

## Quick start: read a file

Save this as `ReadInvoices.java` next to the `invoices.xlsx` from above and run `jbang ReadInvoices.java`.

```java
///usr/bin/env jbang "$0" "$@" ; exit $?
//JAVA 25
//DEPS com.druvu:druvu-lib-excel-reader:2.0.0

import com.druvu.excel.reader.ExcelReader;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

public class ReadInvoices {

    record Invoice(String number, String customer, LocalDate due, BigDecimal amount, boolean paid) {}

    public static void main(String[] args) throws Exception {
        List<Invoice> invoices = ExcelReader.read(Path.of("invoices.xlsx"))
                .sheet("Invoices")
                .rows(row -> new Invoice(
                        row.text("Number"),
                        row.text("Customer"),
                        row.date("Due"),
                        row.decimal("Amount"),
                        row.bool("Paid")));

        for (Invoice invoice : invoices) {
            System.out.println(invoice);
        }
    }
}
```

The two parts are separate artifacts with separate packages:

| Part | Maven artifact | Package and module | Public types |
|---|---|---|---|
| the writer | `com.druvu:druvu-lib-excel-writer` | `com.druvu.excel.writer` | `Excel`, `Sheet`, `Workbook`, `Style`, `Fill`, `Align` |
| the reader | `com.druvu:druvu-lib-excel-reader` | `com.druvu.excel.reader` | `ExcelReader`, `ExcelFile`, `ExcelSheet`, `Row`, `CellFormatException` |

# Writing

## What every sheet gets without asking

- the header row: bold, centred, on grey, in the order the columns were declared
- the header stays in view while scrolling
- a filter on every column, over all rows
- each column as wide as what it holds
- dates shown as dates, whole numbers without a thousands separator, an empty cell where a value is missing

## Columns

A column is a header plus a function from one row to the value to show. There are three forms:

```java
.column("Customer", Invoice::customer)                        // Excel's default look
.column("Amount", Style.MONEY, Invoice::amount)               // one style for the whole column
.column("Amount", invoice -> invoice.paid()                   // a style chosen row by row
        ? Style.MONEY
        : Style.MONEY.withFill(Fill.ORANGE), Invoice::amount)
```

Rows come from any `Iterable` (a `List`, a `Set`) or from a `Stream`.

### What a value may be

| The function answers | The cell holds |
|---|---|
| `String` (any `CharSequence`), an `enum` | text |
| `int`, `long`, `short`, `byte`, `BigDecimal`, `double`, `float` | a number |
| `LocalDate` | a date |
| `LocalDateTime` | a date with the time of day |
| `boolean` | TRUE / FALSE |
| `null`, or an empty `Optional` | nothing - an empty cell |
| an `Optional` holding one of the above | what it holds |

Anything else - an `Instant`, a `List`, an object of your own - is refused with an
`IllegalArgumentException` that names the column. Convert it in the value function:
`.column("Booked", tx -> tx.bookedAt().atZone(zone).toLocalDateTime())`.

## Styles

A `Style` is an immutable value. Start from a predefined one and refine it; the original is never changed.

| Constant | Looks like |
|---|---|
| `Style.NONE` | Excel's default |
| `Style.INTEGER` | `12,345` |
| `Style.MONEY` | `12,345.60` |
| `Style.PERCENT` | `8.10%` for the value `0.081` |
| `Style.DATE` | `2026-09-30` |
| `Style.TIMESTAMP` | `2026-09-30 14:05:00` |
| `Style.HEADER` | bold, centred, on grey - what the header row uses |

```java
Style.MONEY.withBold()                      // bold
Style.MONEY.withFill(Fill.ORANGE)           // a background colour
Style.NONE.withAlign(Align.CENTER)          // Align.AUTO, LEFT, CENTER, RIGHT
Style.NONE.withFormat("0.0000")             // any Excel number format
Style.MONEY.withFill(Fill.GREEN).withBold() // they chain
```

A style that names no number format keeps the column's natural one, so `Style.NONE.withFill(Fill.RED)`
on a date column is still a date.

### Background colours

Predefined: `Fill.NONE`, `Fill.GREEN`, `Fill.RED`, `Fill.YELLOW`, `Fill.ORANGE`, `Fill.BLUE`,
`Fill.LAVENDER`, `Fill.GREY` - Excel's own soft colours, on which black text stays readable.

A colour of your own: `Fill.of("1F3864")` - six hex digits, either case, a leading `#` is fine. There is
no font colour, so how text reads on your own colour is yours to judge.

## Several sheets in one file

```java
Excel.workbook()
        .sheet(Excel.sheet("Invoices", invoices).column("Number", Invoice::number))
        .sheet(Excel.sheet("Customers", customers).column("Name", Customer::name))
        .save(Path.of("books.xlsx"));
```

Sheets appear in the order added. Instead of `save(Path)`, `writeTo(OutputStream)` writes to any stream.

## A totals row

There is no separate footer: a totals row is one more row at the end, styled bold. Give the row type a
flag that says "I am the totals row", and let the columns that do not apply to it answer `null` - an
empty cell. A `record` keeps this short, and its accessors (`Line::item`) are what the columns use:

```java
record Line(String item, Integer quantity, BigDecimal amount, boolean total) {}

List<Line> lines = new ArrayList<>();
lines.add(new Line("Paper", 12, new BigDecimal("54.00"), false));
lines.add(new Line("Toner", 2, new BigDecimal("178.40"), false));

BigDecimal sum = lines.stream().map(Line::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
lines.add(new Line("Total", null, sum, true));            // no quantity on the totals row

Excel.sheet("Stock", lines)
        .column("Item", line -> line.total() ? Style.NONE.withBold() : Style.NONE, Line::item)
        .column("Quantity", Line::quantity)
        .column("Amount", line -> line.total() ? Style.MONEY.withBold() : Style.MONEY, Line::amount)
        .save(Path.of("stock.xlsx"));
```

The totals row is an ordinary row to Excel: sorting or filtering a column moves it with the others.

## What the writer refuses, and why

The writer refuses rather than writes a file that is quietly wrong. Each refusal is an exception whose
message names the column or the sheet.

- **A number Excel would change.** Excel keeps 15 significant digits. A `BigDecimal` or `long` with more
  would be rounded silently by Excel, so it is refused: `1234567890123.45` (15 digits) is written,
  `12345678901234.56` (16) is not. Round it in the value function - or, for an identifier such as an
  account number, answer it as a `String`.
- **A value with no Excel cell type** - see the table above. Also `NaN` and infinite doubles.
- **A sheet without columns, a workbook without sheets, two sheets with one name,** or a sheet name
  Excel itself would reject (longer than 31 characters, or containing `/ \ ? * [ ] :`).

Nothing is written until `save` or `writeTo`. If a write is refused, no file is left behind, and a file
that was already there is left untouched.

## Large sheets

Rows are streamed: they leave memory a batch at a time, so a sheet can be far larger than the heap.
Pass a `Stream` to keep the source lazy as well.

# Reading

## Sheets and rows

The first row of a sheet holds the headers. Every row below it is read by those headers, so the order
of the columns does not matter and a new column disturbs nothing.

```java
ExcelFile file = ExcelReader.read(Path.of("household.xlsx"));

file.sheetNames();                    // the sheets' names, in the order of their tabs
file.sheet("Expenses").rows();        // the rows of one sheet, as a List<Row>
file.firstSheet().rows();             // the first sheet, whatever its name
file.sheet("Expenses").rows(row -> new Expense(row.date("Date"), row.decimal("Amount")));   // each row as a value of yours
```

A row with nothing in it is left out, so blank lines between the data and below it never arrive.
`row.number()` is the row's number as Excel shows it on the left - useful in a message such as
"row 14: no amount". There is nothing to close: each call opens the file, reads it and closes it.

## What a cell gives

Each accessor takes a header and returns the cell under it:

| Accessor | Returns | Reads |
|---|---|---|
| `row.text("Name")` | `String` | text as it is; a number in its plain form (`1001`); a date as `2026-09-30`; a boolean as `TRUE` or `FALSE` |
| `row.decimal("Amount")` | `BigDecimal` | a number, at most 15 significant digits, the way Excel shows it; text that is plain digits with a dot (`-1234.50`) |
| `row.integer("Count")` | `long` | the same, when it is a whole number |
| `row.date("Date")` | `LocalDate` | a cell Excel formats as a date; the text `2026-09-30` |
| `row.timestamp("Booked")` | `LocalDateTime` | a date cell, with or without a time of day; the text `2026-09-30 14:30` |
| `row.bool("Paid")` | `boolean` | Excel's TRUE or FALSE; the text `true` or `false`, in any case |
| `row.isEmpty("Note")` | `boolean` | whether the cell holds nothing, or only spaces |

A formula gives the result Excel saved with the file. A number comes back as Excel shows it: a cell
that shows `0.3` is `0.3`, also when the file stores `0.30000000000000004`. Trailing zeros are not
kept - an amount typed as `1840.50` comes back as `1840.5` - so set the scale when you print money:
`amount.setScale(2, RoundingMode.HALF_UP)`.

## What the reader refuses, and why

The reader refuses rather than hands over a value that is quietly wrong. A cell that does not hold what
was asked of it is refused with a `CellFormatException` whose message names the cell, its header and
what it holds - for example `Expenses!D14 'Amount': text "12,50" is not a number`.

- **An empty cell.** Check a column that may be empty first: `row.isEmpty("Note") ? null : row.text("Note")`.
- **A value that would need a guess.** A number typed as text with a comma, a thousands separator or a
  currency sign (`12,50`, `1'234.50`, `CHF 12.50`); a date typed as text in any form but `2026-09-30`
  (`30/09/2026` could be either order). Format the column as a number or a date in Excel instead.
- **A date with a time of day, read with `date`** - read it with `timestamp`. A cell that holds only a
  time of day is not a date.
- **A cell holding an error** such as `#N/A`, or a formula saved without its result.
- **A header the sheet does not have, or has twice,** and **a sheet the file does not have** - an
  `IllegalArgumentException` that lists the headers, or the sheets, that are there.
- **A file that is not an xlsx:** an `.xls` (Excel 97-2003), a password-protected file, a CSV renamed
  to `.xlsx`.

To refuse one row and read on, catch the exception per row:

```java
for (Row row : ExcelReader.read(Path.of("household.xlsx")).sheet("Expenses").rows()) {
    try {
        System.out.println(row.date("Date") + "  " + row.decimal("Amount"));
    } catch (CellFormatException refused) {
        System.out.println("skipped: " + refused.getMessage());
    }
}
```

`CellFormatException` is in the reader's package: `import com.druvu.excel.reader.CellFormatException;`
and `import com.druvu.excel.reader.Row;`.

## Files from Excel and from Numbers

The reader is tested on files saved by Excel and on files exported from Numbers, with every value typed
in by hand. A file exported from Numbers differs in two ways:

- Its first sheet is Numbers' own "Export Summary". Read your sheet by its name, not with `firstSheet()`.
- Numbers puts the table's name ("Table 1") into the first row, above the headers, and the reader then
  finds no header. In Numbers, hide the name before exporting: select the table, and in the Format
  sidebar's Table tab untick **Table Name**.

# Using it

## With GnuCash books

Together with [druvu-acc](https://github.com/DenissLarka/druvu-acc-parent), a few lines turn a GnuCash
book into a spreadsheet - add both lines to a JBang script:

```java
//DEPS com.druvu:druvu-acc-gnucash-xml:2.2.1
//DEPS com.druvu:druvu-lib-excel-writer:2.0.0
```

## Installation

On **Maven Central**. No extra repository, no credentials. Take the part you use, or both:

```xml
<dependency>
    <groupId>com.druvu</groupId>
    <artifactId>druvu-lib-excel-writer</artifactId>
    <version>2.0.0</version>
</dependency>
<dependency>
    <groupId>com.druvu</groupId>
    <artifactId>druvu-lib-excel-reader</artifactId>
    <version>2.0.0</version>
</dependency>
```

```
//DEPS com.druvu:druvu-lib-excel-writer:2.0.0                  (JBang script)
//DEPS com.druvu:druvu-lib-excel-reader:2.0.0
implementation("com.druvu:druvu-lib-excel-writer:2.0.0")       (Gradle)
implementation("com.druvu:druvu-lib-excel-reader:2.0.0")
```

With the Java module system: `requires com.druvu.excel.writer;` and `requires com.druvu.excel.reader;`

The writer is small (about 150 KB with what it brings along). The reader brings about 3 MB, which is why
it is a part of its own.

## Coming from 1.0.0

Version 1.0.0 was the writer alone. In 2.0.0 two names changed, and nothing else in the writer:

| | 1.0.0 | 2.0.0 |
|---|---|---|
| the artifact | `com.druvu:druvu-lib-excel` | `com.druvu:druvu-lib-excel-writer` |
| the package and the module | `com.druvu.excel` | `com.druvu.excel.writer` |

`com.druvu:druvu-lib-excel:2.0.0` is the parent of the two parts and has no jar: depend on the writer
or the reader.

## Requirements

- Java 25+ (a JBang script fetches it by itself)
- Maven 3.9+ - only to build the library from source

## Build

```
mvn verify
```

## License

[Apache License 2.0](LICENSE)
