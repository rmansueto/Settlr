package com.settlr.csv;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class CsvExporterTest {

  @Test
  void neutralizesCsvFormulaInjectionPrefixes() {
    assertThat(CsvExporter.sanitizeCell("=SUM(A1:A2)")).isEqualTo("'=SUM(A1:A2)");
    assertThat(CsvExporter.sanitizeCell("+cmd|' /C calc'!A0")).isEqualTo("'+cmd|' /C calc'!A0");
    assertThat(CsvExporter.sanitizeCell("-100+20")).isEqualTo("'-100+20");
    assertThat(CsvExporter.sanitizeCell("@SUM(1+1)")).isEqualTo("'@SUM(1+1)");
    assertThat(CsvExporter.sanitizeCell("  =1+1")).isEqualTo("'  =1+1");
    assertThat(CsvExporter.sanitizeCell("Juan Dela Cruz")).isEqualTo("Juan Dela Cruz");
    assertThat(CsvExporter.sanitizeCell(null)).isEmpty();
  }

  @Test
  void writesHeaderAndSanitizedRows() {
    String csv =
        CsvExporter.writeCsv(
            List.of("status", "name", "note"),
            List.of(List.of("UNPAID_ORDER", "=HYPERLINK(\"http://evil\")", "Follow up, ASAP")));

    assertThat(csv).contains("status,name,note");
    assertThat(csv).contains("'=HYPERLINK(");
    assertThat(csv).contains("\"Follow up, ASAP\"");
  }
}
