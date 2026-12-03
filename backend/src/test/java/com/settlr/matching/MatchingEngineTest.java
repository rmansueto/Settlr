package com.settlr.matching;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.Test;

class MatchingEngineTest {

  private static final Instant T0 = Instant.parse("2026-11-01T10:00:00Z");

  private final MatchingEngine engine = new MatchingEngine();

  @Test
  void exactReferenceMatchScoresOnePointZeroZero() {
    Order order = new Order(1, "ORD-1001", T0, 125_000L, "Juan Dela Cruz", "GC-9988-77");
    Payment payment =
        new Payment(
            1, T0.plus(2, ChronoUnit.HOURS), 125_000L, "gc 9988 77", "J. Dela Cruz", "GCash");

    List<MatchResult> results = engine.match(List.of(payment), List.of(order));

    assertThat(results).hasSize(1);
    MatchResult r = results.getFirst();
    assertThat(r.status()).isEqualTo(MatchStatus.MATCHED);
    assertThat(r.confidence()).isEqualByComparingTo(new BigDecimal("1.00"));
    assertThat(r.order()).isEqualTo(order);
    assertThat(r.payment()).isEqualTo(payment);
    assertThat(r.reason()).isNotBlank();
  }

  @Test
  void matchesSameNameWrittenDifferentlyWithoutReference() {
    Order order = new Order(1, "ORD-1002", T0, 50_000L, "Juan Dela Cruz", null);
    Payment payment =
        new Payment(1, T0.plus(4, ChronoUnit.HOURS), 50_000L, null, "Dela Cruz, Mr. Juan", "Maya");

    List<MatchResult> results = engine.match(List.of(payment), List.of(order));

    assertThat(results).hasSize(1);
    MatchResult r = results.getFirst();
    assertThat(r.status()).isEqualTo(MatchStatus.MATCHED);
    assertThat(r.confidence()).isEqualByComparingTo(new BigDecimal("0.95"));
    assertThat(r.reason()).isNotBlank();
  }

  @Test
  void matchesMinorTypoInNameWithinWindow() {
    Order order = new Order(1, "ORD-1003", T0, 85_000L, "Maria Santos", "");
    Payment payment =
        new Payment(1, T0.plus(1, ChronoUnit.DAYS), 85_000L, "", "Maria Sntos", "GCash");

    List<MatchResult> results = engine.match(List.of(payment), List.of(order));

    assertThat(results).hasSize(1);
    assertThat(results.getFirst().status()).isEqualTo(MatchStatus.MATCHED);
    assertThat(results.getFirst().confidence())
        .isBetween(new BigDecimal("0.85"), new BigDecimal("0.95"));
  }

  @Test
  void disambiguatesTwoOrdersWithSameAmountFromDifferentBuyersOnSameDay() {
    Order order1 = new Order(1, "ORD-1", T0, 100_000L, "Ana Reyes", null);
    Order order2 = new Order(2, "ORD-2", T0, 100_000L, "Carlo Mendoza", null);
    Payment paymentForCarlo =
        new Payment(1, T0.plus(1, ChronoUnit.HOURS), 100_000L, null, "Carlo Mendoza", "GCash");

    List<MatchResult> results = engine.match(List.of(paymentForCarlo), List.of(order1, order2));

    assertThat(results).hasSize(2);
    assertThat(results)
        .anySatisfy(
            r -> {
              assertThat(r.status()).isEqualTo(MatchStatus.MATCHED);
              assertThat(r.order()).isEqualTo(order2);
              assertThat(r.payment()).isEqualTo(paymentForCarlo);
            });
    assertThat(results)
        .anySatisfy(
            r -> {
              assertThat(r.status()).isEqualTo(MatchStatus.UNPAID_ORDER);
              assertThat(r.order()).isEqualTo(order1);
              assertThat(r.payment()).isNull();
            });
  }

  @Test
  void matchesSameBuyerTwoOrdersSameAmountTwoPayments() {
    Order order1 = new Order(1, "ORD-1", T0, 75_000L, "Liza Villanueva", null);
    Order order2 =
        new Order(2, "ORD-2", T0.plus(5, ChronoUnit.HOURS), 75_000L, "Liza Villanueva", null);
    Payment payment1 =
        new Payment(1, T0.plus(1, ChronoUnit.HOURS), 75_000L, null, "Liza Villanueva", "GCash");
    Payment payment2 =
        new Payment(2, T0.plus(6, ChronoUnit.HOURS), 75_000L, null, "Liza Villanueva", "GCash");

    List<MatchResult> results = engine.match(List.of(payment1, payment2), List.of(order1, order2));

    assertThat(results).hasSize(2);
    assertThat(results).allMatch(r -> r.status() == MatchStatus.MATCHED);
    assertThat(results)
        .anySatisfy(
            r -> {
              assertThat(r.order()).isEqualTo(order1);
              assertThat(r.payment()).isEqualTo(payment1);
            });
    assertThat(results)
        .anySatisfy(
            r -> {
              assertThat(r.order()).isEqualTo(order2);
              assertThat(r.payment()).isEqualTo(payment2);
            });
  }

  @Test
  void flagsDuplicatePaymentWithSameReferenceAmountAndSenderWithin24Hours() {
    Order order = new Order(1, "ORD-DUP", T0, 60_000L, "Ramon Bautista", "REF-777");
    Payment first =
        new Payment(
            1, T0.plus(10, ChronoUnit.MINUTES), 60_000L, "REF-777", "Ramon Bautista", "GCash");
    Payment duplicate =
        new Payment(2, T0.plus(3, ChronoUnit.HOURS), 60_000L, "ref 777", "Ramon Bautista", "GCash");

    List<MatchResult> results = engine.match(List.of(duplicate, first), List.of(order));

    assertThat(results).hasSize(2);
    assertThat(results)
        .anySatisfy(
            r -> {
              assertThat(r.status()).isEqualTo(MatchStatus.MATCHED);
              assertThat(r.payment()).isEqualTo(first);
              assertThat(r.order()).isEqualTo(order);
            });
    assertThat(results)
        .anySatisfy(
            r -> {
              assertThat(r.status()).isEqualTo(MatchStatus.DUPLICATE_PAYMENT);
              assertThat(r.payment()).isEqualTo(duplicate);
              assertThat(r.order()).isNull();
              assertThat(r.reason()).containsIgnoringCase("duplicate");
            });
  }

  @Test
  void flagsUnderpaymentAndOverpaymentWithReadableDifference() {
    Order orderUnder = new Order(1, "ORD-U", T0, 50_000L, "Elena Navarro", "REF-U");
    Payment paidUnder =
        new Payment(1, T0.plus(1, ChronoUnit.HOURS), 45_000L, "REF-U", "Elena Navarro", "Maya");

    Order orderOver = new Order(2, "ORD-O", T0, 50_000L, "Miguel Torres", null);
    Payment paidOver =
        new Payment(2, T0.plus(1, ChronoUnit.HOURS), 55_000L, null, "Miguel Torres", "Bank");

    List<MatchResult> results =
        engine.match(List.of(paidUnder, paidOver), List.of(orderUnder, orderOver));

    assertThat(results).hasSize(2);
    assertThat(results)
        .anySatisfy(
            r -> {
              assertThat(r.status()).isEqualTo(MatchStatus.AMOUNT_MISMATCH);
              assertThat(r.order()).isEqualTo(orderUnder);
              assertThat(r.reason()).contains("Underpaid by ₱50.00");
            });
    assertThat(results)
        .anySatisfy(
            r -> {
              assertThat(r.status()).isEqualTo(MatchStatus.AMOUNT_MISMATCH);
              assertThat(r.order()).isEqualTo(orderOver);
              assertThat(r.reason()).contains("Overpaid by ₱50.00");
            });
  }

  @Test
  void marksPaymentOutsideDateWindowAsUnpaidAndUnknown() {
    Order order = new Order(1, "ORD-WIN", T0, 40_000L, "Rosa Aquino", null);
    Payment latePayment =
        new Payment(1, T0.plus(5, ChronoUnit.DAYS), 40_000L, null, "Rosa Aquino", "GCash");

    List<MatchResult> results = engine.match(List.of(latePayment), List.of(order));

    assertThat(results).hasSize(2);
    assertThat(results)
        .anySatisfy(
            r -> {
              assertThat(r.status()).isEqualTo(MatchStatus.UNPAID_ORDER);
              assertThat(r.order()).isEqualTo(order);
            });
    assertThat(results)
        .anySatisfy(
            r -> {
              assertThat(r.status()).isEqualTo(MatchStatus.UNKNOWN_PAYMENT);
              assertThat(r.payment()).isEqualTo(latePayment);
            });
  }

  @Test
  void marksWeakNameMatchAndMissingSenderNameAsNeedsReview() {
    Order orderWeak = new Order(1, "ORD-W1", T0, 30_000L, "Juan Reyes", null);
    Payment paymentWeak =
        new Payment(1, T0.plus(2, ChronoUnit.HOURS), 30_000L, null, "Jose Reyes", "GCash");

    Order orderNoName = new Order(2, "ORD-W2", T0, 42_000L, "Paolo Dizon", null);
    Payment paymentNoName =
        new Payment(2, T0.plus(2, ChronoUnit.HOURS), 42_000L, null, null, "Bank");

    List<MatchResult> results =
        engine.match(List.of(paymentWeak, paymentNoName), List.of(orderWeak, orderNoName));

    assertThat(results).hasSize(2);
    assertThat(results)
        .allSatisfy(
            r -> {
              assertThat(r.status()).isEqualTo(MatchStatus.NEEDS_REVIEW);
              assertThat(r.confidence()).isBetween(new BigDecimal("0.50"), new BigDecimal("0.75"));
              assertThat(r.reason()).isNotBlank();
            });
  }

  @Test
  void handlesEmptyInputsCleanly() {
    assertThat(engine.match(List.of(), List.of())).isEmpty();

    Order unpaid = new Order(1, "ORD-E", T0, 10_000L, "Test Buyer", null);
    List<MatchResult> onlyOrder = engine.match(List.of(), List.of(unpaid));
    assertThat(onlyOrder).hasSize(1);
    assertThat(onlyOrder.getFirst().status()).isEqualTo(MatchStatus.UNPAID_ORDER);

    Payment unknown = new Payment(1, T0, 10_000L, null, "Test Sender", "GCash");
    List<MatchResult> onlyPayment = engine.match(List.of(unknown), List.of());
    assertThat(onlyPayment).hasSize(1);
    assertThat(onlyPayment.getFirst().status()).isEqualTo(MatchStatus.UNKNOWN_PAYMENT);
  }

  @Test
  void breaksTiesBySmallerDateDifferenceAndPreservesOneToOneInvariant() {
    Order olderOrder = new Order(1, "ORD-OLD", T0, 50_000L, "Camille Soriano", null);
    Order newerOrder =
        new Order(2, "ORD-NEW", T0.plus(2, ChronoUnit.DAYS), 50_000L, "Camille Soriano", null);
    Payment payment =
        new Payment(
            1,
            T0.plus(2, ChronoUnit.DAYS).plus(1, ChronoUnit.HOURS),
            50_000L,
            null,
            "Camille Soriano",
            "GCash");

    List<MatchResult> results = engine.match(List.of(payment), List.of(olderOrder, newerOrder));

    assertThat(results).hasSize(2);
    assertThat(results)
        .anySatisfy(
            r -> {
              assertThat(r.status()).isEqualTo(MatchStatus.MATCHED);
              assertThat(r.order()).isEqualTo(newerOrder);
              assertThat(r.payment()).isEqualTo(payment);
            });
    assertThat(results)
        .anySatisfy(
            r -> {
              assertThat(r.status()).isEqualTo(MatchStatus.UNPAID_ORDER);
              assertThat(r.order()).isEqualTo(olderOrder);
            });
  }

  @Test
  void doesNotFlagDuplicateOutsideDuplicateWindowHours() {
    Order o1 = new Order(1, "ORD-D1", T0, 60_000L, "Marco Mercado", "REF-SAME");
    Order o2 =
        new Order(2, "ORD-D2", T0.plus(30, ChronoUnit.HOURS), 60_000L, "Marco Mercado", "REF-SAME");
    Payment p1 =
        new Payment(1, T0.plus(1, ChronoUnit.HOURS), 60_000L, "REF-SAME", "Marco Mercado", "GCash");
    Payment p2 =
        new Payment(
            2, T0.plus(31, ChronoUnit.HOURS), 60_000L, "REF-SAME", "Marco Mercado", "GCash");

    List<MatchResult> results = engine.match(List.of(p1, p2), List.of(o1, o2));

    assertThat(results).hasSize(2);
    assertThat(results).allMatch(r -> r.status() == MatchStatus.MATCHED);
  }

  @Test
  void respectsConfiguredAmountTolerance() {
    MatchingConfig tolerant = new MatchingConfig(3, 100L, 0.85, 0.60, 24);
    Order o1 = new Order(1, "ORD-TOL1", T0, 50_000L, "Nina Pascual", "REF-T1");
    Payment p1 =
        new Payment(1, T0.plus(1, ChronoUnit.HOURS), 49_950L, "REF-T1", "Nina Pascual", "Maya");

    List<MatchResult> results = engine.match(List.of(p1), List.of(o1), tolerant);

    assertThat(results).hasSize(1);
    assertThat(results.getFirst().status()).isEqualTo(MatchStatus.MATCHED);
  }
}
