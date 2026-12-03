package com.settlr.csv;

import java.io.IOException;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;

public final class CsvExporter {

  private CsvExporter() {}

  /**
   * Neutralizes CSV formula injection by prefixing cells whose trimmed or raw value starts with
   * '=', '+', '-', or '@' with a single quote.
   */
  public static String sanitizeCell(String value) {
    if (value == null || value.isEmpty()) {
      return "";
    }
    String trimmed = value.stripLeading();
    if (!trimmed.isEmpty()) {
      char first = trimmed.charAt(0);
      if (first == '=' || first == '+' || first == '-' || first == '@') {
        return "'" + value;
      }
    }
    return value;
  }

  public static String writeCsv(List<String> headers, List<List<String>> rows) {
    StringWriter writer = new StringWriter();
    CSVFormat format = CSVFormat.DEFAULT.builder().setHeader(headers.toArray(String[]::new)).get();
    try (CSVPrinter printer = new CSVPrinter(writer, format)) {
      for (List<String> row : rows) {
        List<String> sanitized = new ArrayList<>(row.size());
        for (String cell : row) {
          sanitized.add(sanitizeCell(cell));
        }
        printer.printRecord(sanitized);
      }
    } catch (IOException ex) {
      throw new IllegalStateException("Failed to write CSV export", ex);
    }
    return writer.toString();
  }
}
