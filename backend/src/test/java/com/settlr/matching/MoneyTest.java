package com.settlr.matching;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class MoneyTest {

  @Test
  void parsesPhilippinePesoAndThousandsSeparators() {
    assertThat(Money.parseCentavos("₱1,250.00")).isEqualTo(125_000L);
    assertThat(Money.parseCentavos("PHP 1,250.50")).isEqualTo(125_050L);
    assertThat(Money.parseCentavos("php 500")).isEqualTo(50_000L);
    assertThat(Money.parseCentavos("99.5")).isEqualTo(9_950L);
    assertThat(Money.parseCentavos(" 0.00 ")).isEqualTo(0L);
    assertThat(Money.parseCentavos("$42.75")).isEqualTo(4_275L);
  }

  @Test
  void rejectsInvalidOrEmptyMoneyStrings() {
    assertThatThrownBy(() -> Money.parseCentavos(null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Money.parseCentavos("   "))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Money.parseCentavos("abc"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Money.parseCentavos("12.345"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void formatsCentavosAsPhpString() {
    assertThat(Money.formatPhp(125_000L)).isEqualTo("₱1,250.00");
    assertThat(Money.formatPhp(5_000L)).isEqualTo("₱50.00");
    assertThat(Money.formatPhp(50L)).isEqualTo("₱0.50");
    assertThat(Money.formatPhp(0L)).isEqualTo("₱0.00");
    assertThat(Money.formatPhp(-5_000L)).isEqualTo("-₱50.00");
  }
}
