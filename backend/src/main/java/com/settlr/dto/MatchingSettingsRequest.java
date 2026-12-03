package com.settlr.dto;

import com.settlr.matching.MatchingConfig;

public record MatchingSettingsRequest(
    Integer dateWindowDays,
    Long amountToleranceCentavos,
    Double nameMatchThreshold,
    Double nameReviewThreshold,
    Integer duplicateWindowHours) {

  public MatchingConfig toConfig() {
    MatchingConfig def = MatchingConfig.defaults();
    return new MatchingConfig(
        dateWindowDays != null ? dateWindowDays : def.dateWindowDays(),
        amountToleranceCentavos != null ? amountToleranceCentavos : def.amountToleranceCentavos(),
        nameMatchThreshold != null ? nameMatchThreshold : def.nameMatchThreshold(),
        nameReviewThreshold != null ? nameReviewThreshold : def.nameReviewThreshold(),
        duplicateWindowHours != null ? duplicateWindowHours : def.duplicateWindowHours());
  }
}
