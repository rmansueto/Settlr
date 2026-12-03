package com.settlr.csv;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.settlr.matching.Order;
import com.settlr.matching.Payment;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class CsvParserTest {

  private final CsvParser csvParser = new CsvParser();

  @Test
  void previewsUtf8WithBomAndSemicolonDelimiterUpToFiveRows() {
    String csv =
        "\uFEFFDate;Amount;Ref;Sender;Channel\n"
            + "2026-11-01 09:00:00;\"₱1,250.00\";TXN-1;\"Dela Cruz, Juan\";GCash\n"
            + "2026-11-01 10:00:00;500.00;TXN-2;Maria Santos;Maya\n"
            + "2026-11-01 11:00:00;600.00;TXN-3;Carlo Mendoza;Bank\n"
            + "2026-11-01 12:00:00;700.00;TXN-4;Ana Reyes;GCash\n"
            + "2026-11-01 13:00:00;800.00;TXN-5;Paolo Dizon;Maya\n"
            + "2026-11-01 14:00:00;900.00;TXN-6;Nina Pascual;GCash\n";

    CsvPreview preview = csvParser.preview("payments.csv", csv.getBytes(StandardCharsets.UTF_8));

    assertThat(preview.headers()).containsExactly("Date", "Amount", "Ref", "Sender", "Channel");
    assertThat(preview.delimiter()).isEqualTo(';');
    assertThat(preview.rows()).hasSize(5);
    assertThat(preview.rows().getFirst().get(1)).isEqualTo("₱1,250.00");
    assertThat(preview.rows().getFirst().get(3)).isEqualTo("Dela Cruz, Juan");
  }

  @Test
  void parsesPaymentsWithQuotedCommasVariousDatesAndCurrencyFormats() {
    String csv =
        "paid_at,total,ref_no,name,wallet\n"
            + "\"11/01/2026 14:30\",\"₱1,250.00\",GC-101,\"Dela Cruz, Juan\",GCash\n"
            + "2026-11-02T08:15:00Z,PHP 500,GC-102,Maria Santos,Maya\n"
            + "2026-11-03,750.5, ,\"Santos, \"\"Mia\"\"\",Bank\n";

    PaymentColumnMapping mapping =
        new PaymentColumnMapping("paid_at", "total", "ref_no", "name", "wallet");
    List<Payment> payments =
        csvParser.parsePayments("payments.csv", csv.getBytes(StandardCharsets.UTF_8), mapping);

    assertThat(payments).hasSize(3);
    assertThat(payments.get(0).amountCentavos()).isEqualTo(125_000L);
    assertThat(payments.get(0).paymentDate()).isEqualTo(Instant.parse("2026-11-01T14:30:00Z"));
    assertThat(payments.get(0).senderName()).isEqualTo("Dela Cruz, Juan");
    assertThat(payments.get(1).amountCentavos()).isEqualTo(50_000L);
    assertThat(payments.get(2).amountCentavos()).isEqualTo(75_050L);
    assertThat(payments.get(2).paymentDate()).isEqualTo(Instant.parse("2026-11-03T00:00:00Z"));
    assertThat(payments.get(2).reference()).isNull();
    assertThat(payments.get(2).senderName()).isEqualTo("Santos, \"Mia\"");
  }

  @Test
  void parsesOrdersAndHandlesHeaderOnlyCsv() {
    String headerOnly = "order_id,order_date,amount,buyer,expected_ref\n";
    OrderColumnMapping mapping =
        new OrderColumnMapping("order_id", "order_date", "amount", "buyer", "expected_ref");

    List<Order> orders =
        csvParser.parseOrders("orders.csv", headerOnly.getBytes(StandardCharsets.UTF_8), mapping);

    assertThat(orders).isEmpty();
  }

  @Test
  void rejectsBadDatesAndInvalidAmountsWithRowContext() {
    String badDateCsv = "order_id,order_date,amount\nORD-1,not-a-date,500.00\n";
    OrderColumnMapping mapping =
        new OrderColumnMapping("order_id", "order_date", "amount", null, null);

    assertThatThrownBy(
            () ->
                csvParser.parseOrders(
                    "orders.csv", badDateCsv.getBytes(StandardCharsets.UTF_8), mapping))
        .isInstanceOf(CsvValidationException.class)
        .hasMessageContaining("row 1");

    String badAmountCsv = "order_id,order_date,amount\nORD-1,2026-11-01,abc\n";
    assertThatThrownBy(
            () ->
                csvParser.parseOrders(
                    "orders.csv", badAmountCsv.getBytes(StandardCharsets.UTF_8), mapping))
        .isInstanceOf(CsvValidationException.class)
        .hasMessageContaining("row 1");
  }

  @Test
  void rejectsBinaryContentEmptyFileAndWrongExtension() {
    byte[] pdfBytes = "%PDF-1.4\n\0\0binary".getBytes(StandardCharsets.UTF_8);
    assertThatThrownBy(() -> csvParser.preview("fake.csv", pdfBytes))
        .isInstanceOf(CsvValidationException.class);

    assertThatThrownBy(
            () -> csvParser.preview("notes.txt", "a,b\n1,2\n".getBytes(StandardCharsets.UTF_8)))
        .isInstanceOf(CsvValidationException.class);

    assertThatThrownBy(() -> csvParser.preview("empty.csv", new byte[0]))
        .isInstanceOf(CsvValidationException.class);
  }

  @Test
  void rejectsFilesExceedingMaxRowsOrMaxBytes() {
    StringBuilder tooManyRows = new StringBuilder("order_id,order_date,amount\n");
    for (int i = 1; i <= 5001; i++) {
      tooManyRows.append("ORD-").append(i).append(",2026-11-01,100.00\n");
    }
    OrderColumnMapping mapping =
        new OrderColumnMapping("order_id", "order_date", "amount", null, null);

    assertThatThrownBy(
            () ->
                csvParser.parseOrders(
                    "orders.csv", tooManyRows.toString().getBytes(StandardCharsets.UTF_8), mapping))
        .isInstanceOf(CsvValidationException.class)
        .hasMessageContaining("5,000");

    byte[] oversized = new byte[2 * 1024 * 1024 + 1];
    assertThatThrownBy(() -> csvParser.preview("big.csv", oversized))
        .isInstanceOf(CsvValidationException.class)
        .hasMessageContaining("2 MB");
  }
}
