package com.settlr.matching;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.junit.jupiter.api.Test;

class MatchingAccuracyTest {

  private static final double MIN_ACCURACY = 0.95;

  @Test
  void achievesAtLeastNinetyFivePercentAccuracyOnSyntheticDataset() throws IOException {
    Path sampleDir = resolveSampleDataDir();
    List<Order> orders = loadOrders(sampleDir.resolve("orders.csv"));
    List<Payment> payments = loadPayments(sampleDir.resolve("payments.csv"));
    List<GroundTruthRow> truthRows = loadGroundTruth(sampleDir.resolve("ground_truth.csv"));

    MatchingEngine engine = new MatchingEngine();
    List<MatchResult> results = engine.match(payments, orders);

    Map<Integer, MatchStatus> actualOrderStatuses = new HashMap<>();
    Map<Integer, MatchStatus> actualPaymentStatuses = new HashMap<>();
    for (MatchResult result : results) {
      if (result.order() != null) {
        MatchStatus prev = actualOrderStatuses.put(result.order().rowNumber(), result.status());
        assertThat(prev).as("Order row %d appeared twice", result.order().rowNumber()).isNull();
      }
      if (result.payment() != null) {
        MatchStatus prev = actualPaymentStatuses.put(result.payment().rowNumber(), result.status());
        assertThat(prev).as("Payment row %d appeared twice", result.payment().rowNumber()).isNull();
      }
    }

    assertThat(actualOrderStatuses).hasSize(orders.size());
    assertThat(actualPaymentStatuses).hasSize(payments.size());

    int correct = 0;
    Map<MatchStatus, Map<MatchStatus, Integer>> confusion = new EnumMap<>(MatchStatus.class);
    List<String> mismatches = new ArrayList<>();

    for (GroundTruthRow row : truthRows) {
      MatchStatus actual =
          "ORDER".equals(row.entityType())
              ? actualOrderStatuses.get(row.rowNumber())
              : actualPaymentStatuses.get(row.rowNumber());
      assertThat(actual).isNotNull();

      confusion
          .computeIfAbsent(row.expectedStatus(), ignored -> new EnumMap<>(MatchStatus.class))
          .merge(actual, 1, Integer::sum);

      if (actual == row.expectedStatus()) {
        correct++;
      } else {
        mismatches.add(
            String.format(
                "%s row %d (%s / %s): expected=%s actual=%s",
                row.entityType(),
                row.rowNumber(),
                row.identifier(),
                row.scenario(),
                row.expectedStatus(),
                actual));
      }
    }

    double accuracy = (double) correct / truthRows.size();
    assertThat(accuracy)
        .as(
            "Accuracy %.2f%% (%d/%d) below threshold %.0f%%%nConfusion summary:%n%s%nSample mismatches:%n%s",
            accuracy * 100.0,
            correct,
            truthRows.size(),
            MIN_ACCURACY * 100.0,
            formatConfusion(confusion),
            String.join("\n", mismatches.stream().limit(20).toList()))
        .isGreaterThanOrEqualTo(MIN_ACCURACY);
  }

  private static Path resolveSampleDataDir() {
    Path fromRepoRoot = Path.of("tools", "generate-fake-data", "sample-data");
    if (Files.isDirectory(fromRepoRoot)) {
      return fromRepoRoot;
    }
    Path fromBackend = Path.of("..", "tools", "generate-fake-data", "sample-data");
    if (Files.isDirectory(fromBackend)) {
      return fromBackend;
    }
    throw new IllegalStateException("Could not locate tools/generate-fake-data/sample-data");
  }

  private static List<Order> loadOrders(Path path) throws IOException {
    CSVFormat format = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get();
    List<Order> orders = new ArrayList<>();
    try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8);
        CSVParser parser = format.parse(reader)) {
      int row = 1;
      for (CSVRecord rec : parser) {
        orders.add(
            new Order(
                row++,
                rec.get("order_id"),
                Instant.parse(rec.get("order_date")),
                Money.parseCentavos(rec.get("amount")),
                rec.get("buyer_name"),
                rec.get("expected_reference")));
      }
    }
    return orders;
  }

  private static List<Payment> loadPayments(Path path) throws IOException {
    CSVFormat format = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get();
    List<Payment> payments = new ArrayList<>();
    try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8);
        CSVParser parser = format.parse(reader)) {
      int row = 1;
      for (CSVRecord rec : parser) {
        payments.add(
            new Payment(
                row++,
                Instant.parse(rec.get("payment_date")),
                Money.parseCentavos(rec.get("amount")),
                rec.get("reference"),
                rec.get("sender_name"),
                rec.get("channel")));
      }
    }
    return payments;
  }

  private static List<GroundTruthRow> loadGroundTruth(Path path) throws IOException {
    CSVFormat format = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get();
    List<GroundTruthRow> rows = new ArrayList<>();
    try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8);
        CSVParser parser = format.parse(reader)) {
      for (CSVRecord rec : parser) {
        rows.add(
            new GroundTruthRow(
                rec.get("entity_type"),
                Integer.parseInt(rec.get("row_number")),
                rec.get("identifier"),
                MatchStatus.valueOf(rec.get("expected_status")),
                rec.get("scenario")));
      }
    }
    return rows;
  }

  private static String formatConfusion(Map<MatchStatus, Map<MatchStatus, Integer>> confusion) {
    StringBuilder sb = new StringBuilder();
    for (Map.Entry<MatchStatus, Map<MatchStatus, Integer>> entry : confusion.entrySet()) {
      sb.append("  expected ")
          .append(entry.getKey())
          .append(" -> ")
          .append(entry.getValue())
          .append('\n');
    }
    return sb.toString();
  }

  private record GroundTruthRow(
      String entityType,
      int rowNumber,
      String identifier,
      MatchStatus expectedStatus,
      String scenario) {}
}
