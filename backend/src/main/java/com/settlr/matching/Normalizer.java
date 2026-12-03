package com.settlr.matching;

import java.util.Arrays;
import java.util.Set;
import java.util.regex.Pattern;

public final class Normalizer {

  private static final Pattern COMBINING_MARKS =
      Pattern.compile("\\p{InCombiningDiacriticalMarks}+");
  private static final Pattern NON_ALNUM = Pattern.compile("[^a-z0-9]+");
  private static final Pattern REF_STRIP = Pattern.compile("[\\s-]+");
  private static final Set<String> NOISE_WORDS = Set.of("mr", "mrs", "ms", "miss");

  private Normalizer() {}

  /**
   * Normalizes person names so token order, diacritics, punctuation, and honorifics do not cause
   * false mismatches (e.g. "Dela Cruz, Mr. Juan" == "Juan Dela Cruz").
   */
  public static String normalizeName(String raw) {
    if (raw == null || raw.isBlank()) {
      return "";
    }
    String decomposed = java.text.Normalizer.normalize(raw, java.text.Normalizer.Form.NFD);
    String ascii = COMBINING_MARKS.matcher(decomposed).replaceAll("").toLowerCase();
    String lettersOnly = NON_ALNUM.matcher(ascii).replaceAll(" ").trim();
    if (lettersOnly.isEmpty()) {
      return "";
    }
    String[] tokens =
        Arrays.stream(lettersOnly.split("\\s+"))
            .filter(t -> !t.isEmpty() && !NOISE_WORDS.contains(t))
            .sorted()
            .toArray(String[]::new);
    return String.join(" ", tokens);
  }

  public static String normalizeReference(String raw) {
    if (raw == null || raw.isBlank()) {
      return "";
    }
    return REF_STRIP.matcher(raw.trim()).replaceAll("").toUpperCase();
  }
}
