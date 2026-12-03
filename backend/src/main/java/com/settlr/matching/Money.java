package com.settlr.matching;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Parses and formats monetary amounts strictly as integer centavos to avoid floating-point drift.
 */
public final class Money {

  private static final Pattern CURRENCY_PREFIX =
      Pattern.compile("(?i)^(php|₱|\\$|usd)\\s*|\\s*(php)$");
  private static final Pattern VALID_DECIMAL = Pattern.compile("^-?\\d+(\\.\\d{1,2})?$");

  private Money() {}

  public static long parseCentavos(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new IllegalArgumentException("Amount must not be blank");
    }
    String cleaned = raw.trim().replace(",", "");
    cleaned = CURRENCY_PREFIX.matcher(cleaned).replaceAll("").trim();
    // Handle sign placed before currency symbol, e.g. "-₱50.00"
    if (cleaned.startsWith("-₱") || cleaned.startsWith("-$")) {
      cleaned = "-" + cleaned.substring(2).trim();
    }
    if (!VALID_DECIMAL.matcher(cleaned).matches()) {
      throw new IllegalArgumentException("Invalid monetary amount: " + raw);
    }
    BigDecimal pesos = new BigDecimal(cleaned);
    return pesos.movePointRight(2).longValueExact();
  }

  public static String formatPhp(long centavos) {
    boolean negative = centavos < 0;
    long abs = Math.abs(centavos);
    BigDecimal pesos = BigDecimal.valueOf(abs, 2);
    DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.US);
    DecimalFormat formatter = new DecimalFormat("#,##0.00", symbols);
    return (negative ? "-₱" : "₱") + formatter.format(pesos);
  }
}
