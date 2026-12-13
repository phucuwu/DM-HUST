package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class FinanceF1500501Test {

  @Test
  @Tag("AC-S2-F15-005-01")
  void provesAc00501() {
    var a = new UUID(0, 1);
    var b = new UUID(0, 2);
    var result =
        new UtilitySharePolicy().allocate(BigInteger.valueOf(120000), Map.of(a, 10, b, 20));
    assertThat(result.shares())
        .containsEntry(a, BigInteger.valueOf(40000))
        .containsEntry(b, BigInteger.valueOf(80000));
    assertThat(result.deferred()).isZero();
    assertThatThrownBy(() -> result.shares().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }
}
