package com.settlr.matching;

public record MatchingConfig(
    int dateWindowDays,
    long amountToleranceCentavos,
    double nameMatchThreshold,
    double nameReviewThreshold,
    int duplicateWindowHours) {

  public MatchingConfig {
    if (dateWindowDays < 0) {
      throw new IllegalArgumentException("dateWindowDays must be >= 0");
    }
    if (amountToleranceCentavos < 0) {
      throw new IllegalArgumentException("amountToleranceCentavos must be >= 0");
    }
    if (nameMatchThreshold < 0.0 || nameMatchThreshold > 1.0) {
      throw new IllegalArgumentException("nameMatchThreshold must be between 0.0 and 1.0");
    }
    if (nameReviewThreshold < 0.0 || nameReviewThreshold > nameMatchThreshold) {
      throw new IllegalArgumentException(
          "nameReviewThreshold must be between 0.0 and nameMatchThreshold");
    }
    if (duplicateWindowHours < 0) {
      throw new IllegalArgumentException("duplicateWindowHours must be >= 0");
    }
  }

  public static MatchingConfig defaults() {
    return new MatchingConfig(3, 0L, 0.85, 0.60, 24);
  }
}
