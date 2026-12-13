package vn.edu.hust.dmhust.modules.finance.domain;

import static org.assertj.core.api.Assertions.*;

import java.math.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class FinanceF1500404Test {

  @Test
  @Tag("AC-S2-F15-004-04")
  @Tag("BR-RT-04")
  @Tag("BR-RT-09")
  @Tag("BR-RT-14")
  void provesAc00404() {
    var policy = new BillableNightPolicy(ZoneId.of("Asia/Ho_Chi_Minh"));
    for (int[] example :
        List.of(
            new int[] {2024, 2, 29},
            new int[] {2025, 2, 28},
            new int[] {2026, 4, 30},
            new int[] {2026, 1, 31})) {
      var month = YearMonth.of(example[0], example[1]);
      assertThat(
              policy
                  .rent(
                      month,
                      List.of(
                          new BillableNightPolicy.RentSegment(
                              month.atDay(1), BigInteger.valueOf(example[2] * 10000L), 1)))
                  .total())
          .isEqualTo(BigInteger.valueOf(10000));
    }
    assertThat(
            policy
                .rent(
                    YearMonth.of(2025, 2),
                    List.of(
                        new BillableNightPolicy.RentSegment(
                            LocalDate.of(2025, 2, 1), BigInteger.valueOf(1000000), 4)))
                .total())
        .isEqualTo(BigInteger.valueOf(142857));
  }
}
