package com.settlr.matching;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NormalizerAndSimilarityTest {

  @Test
  void normalizesReorderedAndPunctuatedNamesIdentically() {
    assertThat(Normalizer.normalizeName("Juan Dela Cruz"))
        .isEqualTo(Normalizer.normalizeName("Dela Cruz, Juan"));
    assertThat(Normalizer.normalizeName("Mr. Juan Dela Cruz!"))
        .isEqualTo(Normalizer.normalizeName("Juan Dela Cruz"));
    assertThat(Normalizer.normalizeName("Mrs. María José Santos"))
        .isEqualTo(Normalizer.normalizeName("Jose Maria Santos"));
  }

  @Test
  void handlesNullAndBlankNames() {
    assertThat(Normalizer.normalizeName(null)).isEmpty();
    assertThat(Normalizer.normalizeName("   ")).isEmpty();
    assertThat(Normalizer.normalizeName("Ms.")).isEmpty();
  }

  @Test
  void normalizesReferencesByUppercasingAndStrippingSpacesAndDashes() {
    assertThat(Normalizer.normalizeReference("gc-123 456-ab")).isEqualTo("GC123456AB");
    assertThat(Normalizer.normalizeReference("  ")).isEmpty();
    assertThat(Normalizer.normalizeReference(null)).isEmpty();
  }

  @Test
  void jaroWinklerHandlesExactTypoAndDissimilarNames() {
    double exact = NameSimilarity.compareNames("Juan Dela Cruz", "Dela Cruz, Juan");
    assertThat(exact).isEqualTo(1.0);

    double minorTypo = NameSimilarity.compareNames("Maria Santos", "Maria Sntos");
    assertThat(minorTypo).isGreaterThanOrEqualTo(0.85);

    double different = NameSimilarity.compareNames("Juan Dela Cruz", "Pedro Reyes");
    assertThat(different).isLessThan(0.60);

    assertThat(NameSimilarity.compareNames("", "Maria Santos")).isEqualTo(0.0);
  }
}
