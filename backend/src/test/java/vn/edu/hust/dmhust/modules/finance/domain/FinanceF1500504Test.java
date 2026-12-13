package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class FinanceF1500504Test {

  @Test
  @Tag("AC-S2-F15-005-04")
  void provesAc00504() {
    var p = new UtilitySharePolicy();
    var a = new UUID(0, 1);
    assertThat(p.allocate(BigInteger.valueOf(100000), Map.of(a, 0)).deferred())
        .isEqualTo(BigInteger.valueOf(100000));
    assertThat(p.allocate(BigInteger.valueOf(100000), Map.of(a, 0)).shares()).isEmpty();
    assertThat(p.allocate(BigInteger.ZERO, Map.of()).deferred()).isZero();
  }
}
