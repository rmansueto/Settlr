package com.settlr.matching;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure-Java 6-pass payment reconciliation engine. Guarantees every input payment and order appears
 * in the output list exactly once.
 */
public final class MatchingEngine {

  private static final BigDecimal STRONG_CAP = new BigDecimal("0.95");
  private static final BigDecimal WEAK_MISSING_NAME_CONFIDENCE = new BigDecimal("0.50");
  private static final BigDecimal WEAK_MIN_SIM_CONFIDENCE = new BigDecimal("0.55");
  private static final BigDecimal WEAK_MAX_CONFIDENCE = new BigDecimal("0.75");

  public List<MatchResult> match(List<Payment> payments, List<Order> orders) {
    return match(payments, orders, MatchingConfig.defaults());
  }

  public List<MatchResult> match(
      List<Payment> payments, List<Order> orders, MatchingConfig config) {
    Objects.requireNonNull(payments, "payments must not be null");
    Objects.requireNonNull(orders, "orders must not be null");
    Objects.requireNonNull(config, "config must not be null");

    int pCount = payments.size();
    int oCount = orders.size();
    boolean[] paymentDone = new boolean[pCount];
    boolean[] orderDone = new boolean[oCount];
    List<MatchResult> results = new ArrayList<>(pCount + oCount);

    String[] pNormRef = new String[pCount];
    String[] pNormName = new String[pCount];
    for (int i = 0; i < pCount; i++) {
      Payment p = payments.get(i);
      pNormRef[i] = Normalizer.normalizeReference(p.reference());
      pNormName[i] = Normalizer.normalizeName(p.senderName());
    }

    String[] oNormRef = new String[oCount];
    String[] oNormName = new String[oCount];
    for (int j = 0; j < oCount; j++) {
      Order o = orders.get(j);
      oNormRef[j] = Normalizer.normalizeReference(o.expectedReference());
      oNormName[j] = Normalizer.normalizeName(o.buyerName());
    }

    // Pass 1: Duplicate detection (payments only)
    detectDuplicates(payments, pNormRef, pNormName, config, paymentDone, results);

    // Pass 2: Exact reference match
    runPass(
        payments,
        orders,
        paymentDone,
        orderDone,
        results,
        MatchStatus.MATCHED,
        (pi, oi) -> {
          Payment p = payments.get(pi);
          Order o = orders.get(oi);
          if (pNormRef[pi].isEmpty() || !pNormRef[pi].equals(oNormRef[oi])) {
            return null;
          }
          if (!amountsMatch(p, o, config)) {
            return null;
          }
          return new CandidatePair(
              pi,
              oi,
              1.0,
              absDateDiffMillis(p.paymentDate(), o.orderDate()),
              new BigDecimal("1.00"),
              "Exact reference match ("
                  + pNormRef[pi]
                  + ") and amount "
                  + Money.formatPhp(p.amountCentavos()));
        });

    // Pass 3: Strong match (amount equal, within window, high name similarity)
    runPass(
        payments,
        orders,
        paymentDone,
        orderDone,
        results,
        MatchStatus.MATCHED,
        (pi, oi) -> {
          Payment p = payments.get(pi);
          Order o = orders.get(oi);
          if (!amountsMatch(p, o, config)
              || !isWithinWindow(o.orderDate(), p.paymentDate(), config)) {
            return null;
          }
          if (pNormName[pi].isEmpty() || oNormName[oi].isEmpty()) {
            return null;
          }
          double sim = NameSimilarity.jaroWinkler(pNormName[pi], oNormName[oi]);
          if (sim < config.nameMatchThreshold()) {
            return null;
          }
          BigDecimal conf = scaleConfidence(sim).min(STRONG_CAP);
          return new CandidatePair(
              pi,
              oi,
              sim,
              absDateDiffMillis(p.paymentDate(), o.orderDate()),
              conf,
              String.format(
                  "Amount %s and name match (%.0f%% similarity)",
                  Money.formatPhp(p.amountCentavos()), sim * 100));
        });

    // Pass 4: Weak match (amount equal, within window, moderate name similarity or missing name)
    runPass(
        payments,
        orders,
        paymentDone,
        orderDone,
        results,
        MatchStatus.NEEDS_REVIEW,
        (pi, oi) -> {
          Payment p = payments.get(pi);
          Order o = orders.get(oi);
          if (!amountsMatch(p, o, config)
              || !isWithinWindow(o.orderDate(), p.paymentDate(), config)) {
            return null;
          }
          boolean missingName = pNormName[pi].isEmpty() || oNormName[oi].isEmpty();
          if (missingName) {
            return new CandidatePair(
                pi,
                oi,
                0.50,
                absDateDiffMillis(p.paymentDate(), o.orderDate()),
                WEAK_MISSING_NAME_CONFIDENCE,
                "Amount "
                    + Money.formatPhp(p.amountCentavos())
                    + " matches within date window, but sender or buyer name is missing");
          }
          double sim = NameSimilarity.jaroWinkler(pNormName[pi], oNormName[oi]);
          if (sim < config.nameReviewThreshold() || sim >= config.nameMatchThreshold()) {
            return null;
          }
          BigDecimal conf = mapWeakConfidence(sim, config);
          return new CandidatePair(
              pi,
              oi,
              sim,
              absDateDiffMillis(p.paymentDate(), o.orderDate()),
              conf,
              String.format(
                  "Amount %s matches within date window; partial name match (%.0f%%)",
                  Money.formatPhp(p.amountCentavos()), sim * 100));
        });

    // Pass 5: Amount mismatch (reference or strong name match within window, amount differs)
    runPass(
        payments,
        orders,
        paymentDone,
        orderDone,
        results,
        MatchStatus.AMOUNT_MISMATCH,
        (pi, oi) -> {
          Payment p = payments.get(pi);
          Order o = orders.get(oi);
          if (amountsMatch(p, o, config)
              || !isWithinWindow(o.orderDate(), p.paymentDate(), config)) {
            return null;
          }
          boolean refMatches = !pNormRef[pi].isEmpty() && pNormRef[pi].equals(oNormRef[oi]);
          double sim =
              (pNormName[pi].isEmpty() || oNormName[oi].isEmpty())
                  ? 0.0
                  : NameSimilarity.jaroWinkler(pNormName[pi], oNormName[oi]);
          if (!refMatches && sim < config.nameMatchThreshold()) {
            return null;
          }
          double score = refMatches ? 1.0 : sim;
          BigDecimal conf =
              refMatches
                  ? new BigDecimal("0.90")
                  : scaleConfidence(sim).min(new BigDecimal("0.85"));
          long diff = p.amountCentavos() - o.amountCentavos();
          String direction = diff < 0 ? "Underpaid by " : "Overpaid by ";
          String reason =
              direction
                  + Money.formatPhp(Math.abs(diff))
                  + " (expected "
                  + Money.formatPhp(o.amountCentavos())
                  + ", received "
                  + Money.formatPhp(p.amountCentavos())
                  + ")";
          return new CandidatePair(
              pi, oi, score, absDateDiffMillis(p.paymentDate(), o.orderDate()), conf, reason);
        });

    // Pass 6: Leftovers
    for (int j = 0; j < oCount; j++) {
      if (!orderDone[j]) {
        Order o = orders.get(j);
        results.add(
            new MatchResult(
                null,
                o,
                MatchStatus.UNPAID_ORDER,
                new BigDecimal("1.00"),
                "No matching payment found for order "
                    + o.orderId()
                    + " ("
                    + Money.formatPhp(o.amountCentavos())
                    + ")"));
      }
    }
    for (int i = 0; i < pCount; i++) {
      if (!paymentDone[i]) {
        Payment p = payments.get(i);
        results.add(
            new MatchResult(
                p,
                null,
                MatchStatus.UNKNOWN_PAYMENT,
                new BigDecimal("1.00"),
                "No matching order found for payment of " + Money.formatPhp(p.amountCentavos())));
      }
    }

    return results;
  }

  private void detectDuplicates(
      List<Payment> payments,
      String[] pNormRef,
      String[] pNormName,
      MatchingConfig config,
      boolean[] paymentDone,
      List<MatchResult> results) {
    Map<DuplicateKey, List<Integer>> groups = new HashMap<>();
    for (int i = 0; i < payments.size(); i++) {
      if (pNormRef[i].isEmpty()) {
        continue;
      }
      DuplicateKey key =
          new DuplicateKey(pNormRef[i], payments.get(i).amountCentavos(), pNormName[i]);
      groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(i);
    }

    long windowSeconds = config.duplicateWindowHours() * 3600L;
    for (List<Integer> indices : groups.values()) {
      if (indices.size() < 2) {
        continue;
      }
      indices.sort(
          Comparator.comparing((Integer idx) -> payments.get(idx).paymentDate())
              .thenComparingInt(idx -> payments.get(idx).rowNumber()));

      Payment anchor = payments.get(indices.getFirst());
      for (int k = 1; k < indices.size(); k++) {
        int dupIdx = indices.get(k);
        Payment candidate = payments.get(dupIdx);
        long secondsBetween =
            Duration.between(anchor.paymentDate(), candidate.paymentDate()).getSeconds();
        if (secondsBetween <= windowSeconds) {
          paymentDone[dupIdx] = true;
          results.add(
              new MatchResult(
                  candidate,
                  null,
                  MatchStatus.DUPLICATE_PAYMENT,
                  new BigDecimal("1.00"),
                  "Duplicate payment: matches reference "
                      + pNormRef[dupIdx]
                      + " and amount "
                      + Money.formatPhp(candidate.amountCentavos())
                      + " from row #"
                      + anchor.rowNumber()));
        } else {
          anchor = candidate;
        }
      }
    }
  }

  private void runPass(
      List<Payment> payments,
      List<Order> orders,
      boolean[] paymentDone,
      boolean[] orderDone,
      List<MatchResult> results,
      MatchStatus status,
      PairScorer scorer) {
    List<CandidatePair> candidates = new ArrayList<>();
    for (int pi = 0; pi < payments.size(); pi++) {
      if (paymentDone[pi]) {
        continue;
      }
      for (int oi = 0; oi < orders.size(); oi++) {
        if (orderDone[oi]) {
          continue;
        }
        CandidatePair pair = scorer.score(pi, oi);
        if (pair != null) {
          candidates.add(pair);
        }
      }
    }

    candidates.sort(
        Comparator.comparingDouble(CandidatePair::score)
            .reversed()
            .thenComparingLong(CandidatePair::dateDiffMillis)
            .thenComparingInt(c -> payments.get(c.paymentIdx()).rowNumber())
            .thenComparingInt(c -> orders.get(c.orderIdx()).rowNumber()));

    for (CandidatePair pair : candidates) {
      if (paymentDone[pair.paymentIdx()] || orderDone[pair.orderIdx()]) {
        continue;
      }
      paymentDone[pair.paymentIdx()] = true;
      orderDone[pair.orderIdx()] = true;
      results.add(
          new MatchResult(
              payments.get(pair.paymentIdx()),
              orders.get(pair.orderIdx()),
              status,
              pair.confidence(),
              pair.reason()));
    }
  }

  private static boolean amountsMatch(Payment p, Order o, MatchingConfig config) {
    return Math.abs(p.amountCentavos() - o.amountCentavos()) <= config.amountToleranceCentavos();
  }

  private static boolean isWithinWindow(
      Instant orderDate, Instant paymentDate, MatchingConfig config) {
    long diffMillis = paymentDate.toEpochMilli() - orderDate.toEpochMilli();
    long maxMillis = Duration.ofDays(config.dateWindowDays()).toMillis();
    return diffMillis >= 0 && diffMillis <= maxMillis;
  }

  private static long absDateDiffMillis(Instant a, Instant b) {
    return Math.abs(a.toEpochMilli() - b.toEpochMilli());
  }

  private static BigDecimal scaleConfidence(double value) {
    return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
  }

  private static BigDecimal mapWeakConfidence(double sim, MatchingConfig config) {
    double span = config.nameMatchThreshold() - config.nameReviewThreshold();
    double ratio = span <= 0.0 ? 0.0 : (sim - config.nameReviewThreshold()) / span;
    double mapped = 0.55 + ratio * 0.20;
    return scaleConfidence(mapped).max(WEAK_MIN_SIM_CONFIDENCE).min(WEAK_MAX_CONFIDENCE);
  }

  @FunctionalInterface
  private interface PairScorer {
    CandidatePair score(int paymentIdx, int orderIdx);
  }

  private record DuplicateKey(String normalizedRef, long amountCentavos, String normalizedSender) {}

  private record CandidatePair(
      int paymentIdx,
      int orderIdx,
      double score,
      long dateDiffMillis,
      BigDecimal confidence,
      String reason) {}
}
