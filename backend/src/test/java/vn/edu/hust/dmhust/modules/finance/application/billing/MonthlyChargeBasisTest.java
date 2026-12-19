package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.*;

import java.math.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;

class MonthlyChargeBasisTest {
  private final UUID student = UUID.randomUUID(),
      room = UUID.randomUUID(),
      type = UUID.randomUUID();
  private final LocalDate month = LocalDate.of(2026, 11, 1);
  private final MonthlyChargeBasis basis = new MonthlyChargeBasis(JsonMapper.builder().build());

  private BillingIssueRecord.Line line(BigInteger amount) {
    return new BillingIssueRecord.Line(
        UUID.randomUUID(),
        room,
        type,
        month,
        BillingIssueRecord.Kind.RENT,
        1,
        30,
        BigDecimal.ONE,
        "{\"numerator\":100}",
        amount,
        "round-v1",
        "assignment-v1",
        "{\"stay\":\"stay-v1\"}",
        "rent-v1",
        null,
        null);
  }

  private MonthlyChargeAdmission.Calculation calculation(
      String source, List<BillingIssueRecord.Line> lines, String coverage) {
    return new MonthlyChargeAdmission.Calculation(
        student, month, Instant.parse("2026-12-02T00:00:00Z"), lines, source, coverage);
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-04")
  void contradictoryOrMalformedSourceReasonsCannotMintAReadyFingerprint() {
    for (var coverage :
        List.of(
            "{\"complete\":true,\"reasons\":[\"UNAVAILABLE\"]}",
            "{\"complete\":true,\"reasons\":\"MISSING\"}",
            "{\"complete\":true,\"reasons\":[\"UNKNOWN\"]}",
            "{\"complete\":false,\"reasons\":[\"UNKNOWN\"]}",
            "{\"complete\":false,\"reasons\":[]}")) {
      assertThatIllegalArgumentException()
          .isThrownBy(() -> basis.evaluate(calculation("{}", List.of(), coverage)));
    }
    assertThat(
            basis
                .evaluate(
                    calculation(
                        "{}", List.of(), "{\"complete\":false,\"reasons\":[\"UNAVAILABLE\"]}"))
                .complete())
        .isFalse();
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-03")
  @Tag("AC-S2-F15-006-04")
  void stableFingerprintBindsExactSourceAndChargesButNotGeneratedLineIdsOrJsonFieldOrder() {
    var first =
        basis.evaluate(
            calculation(
                "{\"a\":1,\"b\":2}",
                List.of(line(BigInteger.valueOf(100))),
                "{\"complete\":true}"));
    var equivalent =
        basis.evaluate(
            calculation(
                "{\"b\":2.0,\"a\":1.0}",
                List.of(line(BigInteger.valueOf(100))),
                "{\"complete\":true}"));
    assertThat(equivalent.fingerprint()).isEqualTo(first.fingerprint());
    assertThat(basis.matches(first.previewJson(), equivalent)).isTrue();
    var changedCharge =
        basis.evaluate(
            calculation(
                "{\"a\":1,\"b\":2}",
                List.of(line(BigInteger.valueOf(101))),
                "{\"complete\":true}"));
    assertThat(basis.matches(first.previewJson(), changedCharge)).isFalse();
    var large =
        basis.evaluate(
            calculation("{\"n\":9007199254740993.000001}", List.of(), "{\"complete\":true}"));
    var changedExact =
        basis.evaluate(
            calculation("{\"n\":9007199254740993.000002}", List.of(), "{\"complete\":true}"));
    assertThat(large.fingerprint()).isNotEqualTo(changedExact.fingerprint());
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-03")
  @Tag("AC-S2-F15-006-04")
  void wholeTotalIsDerivedAndBoundedAndExplicitIncompleteCoverageDoesNotBecomeReady() {
    var a = line(BigInteger.valueOf(100));
    var b = line(BigInteger.TEN);
    var result = basis.evaluate(calculation("{}", List.of(a, b), "{\"complete\":false}"));
    var reversed = basis.evaluate(calculation("{}", List.of(b, a), "{\"complete\":false}"));
    assertThat(result.total()).isEqualTo(BigInteger.valueOf(110));
    assertThat(result.complete()).isFalse();
    assertThat(result.fingerprint()).isEqualTo(reversed.fingerprint());
    assertThatIllegalArgumentException()
        .isThrownBy(() -> basis.evaluate(calculation("{}", List.of(), "{}")));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            basis.evaluate(
                calculation(
                    "{}",
                    List.of(
                        line(BigInteger.TEN.pow(28).subtract(BigInteger.ONE)),
                        line(BigInteger.ONE)),
                    "{\"complete\":true}")));
    assertThatThrownBy(() ->
            basis.evaluate(calculation("{\"n\":1,\"n\":2}", List.of(), "{\"complete\":true}")))
        .isInstanceOf(JacksonException.class);
    assertThat(basis.sameCoverage("{\"complete\":false}", "{\"complete\":true}")).isFalse();
  }
}
