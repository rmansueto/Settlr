package com.settlr.matching;

/** Pure Java Jaro-Winkler string similarity for normalized buyer/sender names. */
public final class NameSimilarity {

  private static final double WINKLER_BOOST_THRESHOLD = 0.7;
  private static final double WINKLER_PREFIX_SCALE = 0.1;
  private static final int MAX_PREFIX_LENGTH = 4;

  private NameSimilarity() {}

  public static double compareNames(String rawFirst, String rawSecond) {
    String a = Normalizer.normalizeName(rawFirst);
    String b = Normalizer.normalizeName(rawSecond);
    return jaroWinkler(a, b);
  }

  public static double jaroWinkler(String a, String b) {
    if (a == null || b == null || a.isEmpty() || b.isEmpty()) {
      return 0.0;
    }
    if (a.equals(b)) {
      return 1.0;
    }

    double jaro = jaro(a, b);
    if (jaro < WINKLER_BOOST_THRESHOLD) {
      return jaro;
    }

    int prefix = 0;
    int maxPrefix = Math.min(MAX_PREFIX_LENGTH, Math.min(a.length(), b.length()));
    while (prefix < maxPrefix && a.charAt(prefix) == b.charAt(prefix)) {
      prefix++;
    }
    return jaro + prefix * WINKLER_PREFIX_SCALE * (1.0 - jaro);
  }

  private static double jaro(String a, String b) {
    int maxDist = Math.max(a.length(), b.length()) / 2 - 1;
    if (maxDist < 0) {
      maxDist = 0;
    }

    boolean[] aMatched = new boolean[a.length()];
    boolean[] bMatched = new boolean[b.length()];

    int matches = 0;
    for (int i = 0; i < a.length(); i++) {
      int start = Math.max(0, i - maxDist);
      int end = Math.min(b.length() - 1, i + maxDist);
      for (int j = start; j <= end; j++) {
        if (!bMatched[j] && a.charAt(i) == b.charAt(j)) {
          aMatched[i] = true;
          bMatched[j] = true;
          matches++;
          break;
        }
      }
    }

    if (matches == 0) {
      return 0.0;
    }

    int transpositions = 0;
    int bIdx = 0;
    for (int i = 0; i < a.length(); i++) {
      if (!aMatched[i]) {
        continue;
      }
      while (!bMatched[bIdx]) {
        bIdx++;
      }
      if (a.charAt(i) != b.charAt(bIdx)) {
        transpositions++;
      }
      bIdx++;
    }

    double m = matches;
    return (m / a.length() + m / b.length() + (m - transpositions / 2.0) / m) / 3.0;
  }
}
