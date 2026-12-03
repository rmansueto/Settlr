package com.settlr.csv;

import com.settlr.matching.Money;
import com.settlr.matching.Order;
import com.settlr.matching.Payment;
import java.io.IOException;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

@Component
public class CsvParser {

  public static final int MAX_FILE_BYTES = 2 * 1024 * 1024;
  public static final int MAX_DATA_ROWS = 5_000;
  private static final int PREVIEW_ROW_LIMIT = 5;

  private static final List<DateTimeFormatter> DATETIME_FORMATTERS =
      List.of(
          DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
          DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
          DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"),
          DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm"),
          DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm:ss"),
          DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm"),
          DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"),
          DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"),
          DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a", Locale.US),
          DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm", Locale.US));

  private static final List<DateTimeFormatter> DATE_FORMATTERS =
      List.of(
          DateTimeFormatter.ISO_LOCAL_DATE,
          DateTimeFormatter.ofPattern("yyyy/MM/dd"),
          DateTimeFormatter.ofPattern("MM/dd/yyyy"),
          DateTimeFormatter.ofPattern("dd/MM/yyyy"),
          DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US),
          DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.US));

  public CsvPreview preview(String filename, byte[] bytes) {
    ParsedCsv parsed = parseRaw(filename, bytes);
    List<List<String>> previewRows = new ArrayList<>();
    for (int i = 0; i < Math.min(PREVIEW_ROW_LIMIT, parsed.records().size()); i++) {
      CSVRecord rec = parsed.records().get(i);
      List<String> row = new ArrayList<>(parsed.headers().size());
      for (int c = 0; c < parsed.headers().size(); c++) {
        row.add(c < rec.size() ? rec.get(c) : "");
      }
      previewRows.add(row);
    }
    return new CsvPreview(parsed.headers(), previewRows, parsed.delimiter());
  }

  public List<Payment> parsePayments(String filename, byte[] bytes, PaymentColumnMapping mapping) {
    if (mapping == null) {
      throw new CsvValidationException("Payment column mapping is required");
    }
    ParsedCsv parsed = parseRaw(filename, bytes);
    requireHeader(parsed.headers(), mapping.paymentDate(), "paymentDate");
    requireHeader(parsed.headers(), mapping.amount(), "amount");
    requireOptionalHeader(parsed.headers(), mapping.reference(), "reference");
    requireOptionalHeader(parsed.headers(), mapping.senderName(), "senderName");
    requireOptionalHeader(parsed.headers(), mapping.channel(), "channel");

    List<Payment> payments = new ArrayList<>(parsed.records().size());
    int rowNumber = 1;
    for (CSVRecord rec : parsed.records()) {
      Instant date =
          parseDate(getRequired(rec, mapping.paymentDate(), rowNumber), rowNumber, "paymentDate");
      long amount = parseAmount(getRequired(rec, mapping.amount(), rowNumber), rowNumber, "amount");
      String ref = getOptional(rec, mapping.reference());
      String sender = getOptional(rec, mapping.senderName());
      String channel = getOptional(rec, mapping.channel());
      payments.add(new Payment(rowNumber, date, amount, ref, sender, channel));
      rowNumber++;
    }
    return payments;
  }

  public List<Order> parseOrders(String filename, byte[] bytes, OrderColumnMapping mapping) {
    if (mapping == null) {
      throw new CsvValidationException("Order column mapping is required");
    }
    ParsedCsv parsed = parseRaw(filename, bytes);
    requireHeader(parsed.headers(), mapping.orderId(), "orderId");
    requireHeader(parsed.headers(), mapping.orderDate(), "orderDate");
    requireHeader(parsed.headers(), mapping.amount(), "amount");
    requireOptionalHeader(parsed.headers(), mapping.buyerName(), "buyerName");
    requireOptionalHeader(parsed.headers(), mapping.expectedReference(), "expectedReference");

    List<Order> orders = new ArrayList<>(parsed.records().size());
    int rowNumber = 1;
    for (CSVRecord rec : parsed.records()) {
      String orderId = getRequired(rec, mapping.orderId(), rowNumber);
      Instant date =
          parseDate(getRequired(rec, mapping.orderDate(), rowNumber), rowNumber, "orderDate");
      long amount = parseAmount(getRequired(rec, mapping.amount(), rowNumber), rowNumber, "amount");
      String buyer = getOptional(rec, mapping.buyerName());
      String expectedRef = getOptional(rec, mapping.expectedReference());
      orders.add(new Order(rowNumber, orderId, date, amount, buyer, expectedRef));
      rowNumber++;
    }
    return orders;
  }

  private ParsedCsv parseRaw(String filename, byte[] bytes) {
    validateFileBasics(filename, bytes);
    String content = decodeUtf8(bytes);
    if (content.startsWith("\uFEFF")) {
      content = content.substring(1);
    }
    if (content.isBlank()) {
      throw new CsvValidationException("CSV file is empty");
    }

    char delimiter = detectDelimiter(content);
    CSVFormat format =
        CSVFormat.DEFAULT
            .builder()
            .setDelimiter(delimiter)
            .setHeader()
            .setSkipHeaderRecord(true)
            .setIgnoreEmptyLines(true)
            .setTrim(true)
            .get();

    try (CSVParser parser = format.parse(new StringReader(content))) {
      List<String> headers = parser.getHeaderNames().stream().map(String::trim).toList();
      if (headers.isEmpty() || headers.stream().allMatch(String::isBlank)) {
        throw new CsvValidationException("CSV file must include a header row");
      }

      List<CSVRecord> records = new ArrayList<>();
      for (CSVRecord record : parser) {
        if (records.size() >= MAX_DATA_ROWS) {
          throw new CsvValidationException("CSV file exceeds the maximum limit of 5,000 rows");
        }
        records.add(record);
      }
      return new ParsedCsv(headers, records, delimiter);
    } catch (IOException ex) {
      throw new CsvValidationException("Failed to read CSV content: " + ex.getMessage());
    } catch (IllegalArgumentException ex) {
      throw new CsvValidationException("Malformed CSV header or row: " + ex.getMessage());
    }
  }

  private static void validateFileBasics(String filename, byte[] bytes) {
    if (bytes == null || bytes.length == 0) {
      throw new CsvValidationException("CSV file is empty");
    }
    if (bytes.length > MAX_FILE_BYTES) {
      throw new CsvValidationException("CSV file exceeds maximum allowed size of 2 MB");
    }
    if (filename != null
        && !filename.isBlank()
        && !filename.toLowerCase(Locale.ROOT).endsWith(".csv")) {
      throw new CsvValidationException("Only .csv files are supported");
    }
    if (looksBinaryOrNonCsv(bytes)) {
      throw new CsvValidationException("File content is not a valid text CSV");
    }
  }

  private static boolean looksBinaryOrNonCsv(byte[] bytes) {
    // Reject common non-CSV magic headers (PDF, ZIP/XLSX, PNG, JPEG)
    if (bytes.length >= 4) {
      if (bytes[0] == '%' && bytes[1] == 'P' && bytes[2] == 'D' && bytes[3] == 'F') {
        return true;
      }
      if (bytes[0] == 'P' && bytes[1] == 'K' && bytes[2] == 0x03 && bytes[3] == 0x04) {
        return true;
      }
      if ((bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') {
        return true;
      }
    }
    int sampleLen = Math.min(bytes.length, 4096);
    for (int i = 0; i < sampleLen; i++) {
      int b = bytes[i] & 0xFF;
      if (b == 0) {
        return true;
      }
      if (b < 0x20 && b != '\t' && b != '\n' && b != '\r') {
        return true;
      }
    }
    return false;
  }

  private static String decodeUtf8(byte[] bytes) {
    try {
      return StandardCharsets.UTF_8
          .newDecoder()
          .onMalformedInput(CodingErrorAction.REPORT)
          .onUnmappableCharacter(CodingErrorAction.REPORT)
          .decode(ByteBuffer.wrap(bytes))
          .toString();
    } catch (CharacterCodingException ex) {
      throw new CsvValidationException("CSV file must be valid UTF-8 text");
    }
  }

  private static char detectDelimiter(String content) {
    int commaCount = 0;
    int semicolonCount = 0;
    boolean inQuotes = false;
    for (int i = 0; i < content.length(); i++) {
      char c = content.charAt(i);
      if (c == '"') {
        inQuotes = !inQuotes;
      } else if ((c == '\n' || c == '\r') && !inQuotes) {
        break;
      } else if (!inQuotes) {
        if (c == ',') {
          commaCount++;
        } else if (c == ';') {
          semicolonCount++;
        }
      }
    }
    return semicolonCount > commaCount ? ';' : ',';
  }

  private static void requireHeader(List<String> headers, String column, String fieldName) {
    if (column == null || column.isBlank()) {
      throw new CsvValidationException("Missing column mapping for required field: " + fieldName);
    }
    if (!headers.contains(column)) {
      throw new CsvValidationException(
          "Mapped column '" + column + "' for '" + fieldName + "' was not found in CSV headers");
    }
  }

  private static void requireOptionalHeader(List<String> headers, String column, String fieldName) {
    if (column != null && !column.isBlank() && !headers.contains(column)) {
      throw new CsvValidationException(
          "Mapped column '" + column + "' for '" + fieldName + "' was not found in CSV headers");
    }
  }

  private static String getRequired(CSVRecord rec, String column, int rowNumber) {
    String val = rec.get(column);
    if (val == null || val.isBlank()) {
      throw new CsvValidationException(
          "Missing required value in column '" + column + "' at row " + rowNumber);
    }
    return val.trim();
  }

  private static String getOptional(CSVRecord rec, String column) {
    if (column == null || column.isBlank()) {
      return null;
    }
    String val = rec.get(column);
    return (val == null || val.isBlank()) ? null : val.trim();
  }

  private static long parseAmount(String raw, int rowNumber, String fieldName) {
    try {
      return Money.parseCentavos(raw);
    } catch (IllegalArgumentException ex) {
      throw new CsvValidationException(
          "Invalid amount '" + raw + "' for " + fieldName + " at row " + rowNumber);
    }
  }

  private static Instant parseDate(String raw, int rowNumber, String fieldName) {
    String value = raw.trim();
    try {
      return Instant.parse(value);
    } catch (DateTimeParseException ignored) {
    }
    try {
      return OffsetDateTime.parse(value).toInstant();
    } catch (DateTimeParseException ignored) {
    }
    for (DateTimeFormatter fmt : DATETIME_FORMATTERS) {
      try {
        return LocalDateTime.parse(value, fmt).toInstant(ZoneOffset.UTC);
      } catch (DateTimeParseException ignored) {
      }
    }
    for (DateTimeFormatter fmt : DATE_FORMATTERS) {
      try {
        return LocalDate.parse(value, fmt).atStartOfDay(ZoneOffset.UTC).toInstant();
      } catch (DateTimeParseException ignored) {
      }
    }
    throw new CsvValidationException(
        "Unrecognized date '" + raw + "' for " + fieldName + " at row " + rowNumber);
  }

  private record ParsedCsv(List<String> headers, List<CSVRecord> records, char delimiter) {}
}
