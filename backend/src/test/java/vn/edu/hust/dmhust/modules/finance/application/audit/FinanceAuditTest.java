package vn.edu.hust.dmhust.modules.finance.application.audit;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class FinanceAuditTest {

  @Test
  @Tag("AC-S2-F15-010-01")
  void anEntryCarriesTheFinanceDomainRoleEffectiveTimeAndNoCorrectsLink() {
    var actor = UUID.randomUUID();
    var target = UUID.randomUUID();
    var effective = FinanceAudit.monthStart(LocalDate.of(2027, 1, 1));

    var entry =
        FinanceAudit.byFinanceStaff(
            actor,
            FinanceAudit.TARIFF_AMENDED,
            FinanceAudit.TARGET_TARIFF,
            target,
            Map.of(),
            Map.of(),
            "  Rate correction  ",
            effective);

    assertThat(effective).isEqualTo(Instant.parse("2026-12-31T17:00:00Z"));
    assertThat(entry.actorAccountId()).isEqualTo(actor);
    assertThat(entry.targetId()).isEqualTo(target.toString());
    assertThat(entry.context().domain()).isEqualTo("FINANCE");
    assertThat(entry.context().actorRole()).isEqualTo("FINANCE_STAFF");
    assertThat(entry.context().effectiveAt()).isEqualTo(effective);
    assertThat(entry.context().correctsEventId()).isNull();
    // AU-5: the audit copy loses only the surrounding whitespace.
    assertThat(entry.reason()).isEqualTo("Rate correction");
  }

  @Test
  @Tag("AC-S2-F15-010-01")
  void theLongestValidFinanceReasonFitsWithSupplementaryCharacters() {
    var reason = "\uD83D\uDCA7".repeat(1000);

    var entry =
        FinanceAudit.byFinanceStaff(
            UUID.randomUUID(),
            FinanceAudit.CHARGE_ADJUSTED,
            FinanceAudit.TARGET_ADJUSTMENT,
            UUID.randomUUID(),
            Map.of(),
            Map.of(),
            reason,
            null);

    assertThat(entry.reason()).isEqualTo(reason);
  }

  @Test
  @Tag("AC-S2-F15-010-01")
  void onlyCatalogEventTypesAreWritten() {
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            FinanceAudit.byFinanceStaff(
                UUID.randomUUID(),
                "INVOICE_PAID",
                FinanceAudit.TARGET_INVOICE,
                UUID.randomUUID(),
                Map.of(),
                Map.of(),
                null,
                null));
    assertThat(FinanceAudit.EVENT_TYPES).hasSize(12).contains(FinanceAudit.MONTH_RESULT_REOPENED);
  }

  @Test
  @Tag("AC-S2-F15-010-01")
  void valuesKeepExactDecimalsAsTextAndIdsAsStrings() {
    var id = UUID.randomUUID();

    var values =
        FinanceAudit.values(
            "price",
            new BigDecimal("10.000000"),
            "total",
            BigInteger.valueOf(-10),
            "id",
            id,
            "ids",
            List.of(id),
            "revision",
            2L,
            "cancelled",
            true,
            "to",
            null);

    assertThat(values)
        .containsEntry("price", "10.000000")
        .containsEntry("total", "-10")
        .containsEntry("id", id.toString())
        .containsEntry("ids", List.of(id.toString()))
        .containsEntry("revision", 2L)
        .containsEntry("cancelled", true)
        .containsEntry("to", null);
    assertThat(values.keySet())
        .containsExactly("price", "total", "id", "ids", "revision", "cancelled", "to");
  }
}
