package vn.edu.hust.dmhust.platform.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Slice;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.platform.audit.AuditQuery.AuditCorrectionRef;
import vn.edu.hust.dmhust.support.PostgresIT;

/** S2-F17 T038: the audit search with business context, on the real schema. */
class AuditSearchIT extends PostgresIT {

  @Autowired private AuditRecorder recorder;
  @Autowired private AuditQuery query;
  @Autowired private PlatformTransactionManager transactions;
  @Autowired private JdbcTemplate jdbc;

  private TransactionTemplate tx;

  @BeforeEach
  void setUp() {
    tx = new TransactionTemplate(transactions);
  }

  @Test
  @Tag("AC-S2-F17-008-01")
  void eachFilterAloneAndCombinedFindsTheRightRowsNewestFirst() {
    UUID actor = UUID.randomUUID();
    String invoice = "INV-" + UUID.randomUUID();
    record(actor, "PAYMENT_CONFIRMED", "INVOICE", invoice, "FINANCE", null);
    record(actor, "CHARGE_ADJUSTED", "INVOICE", invoice, "FINANCE", null);
    record(UUID.randomUUID(), "ROOM_ALLOCATED", "ASSIGNMENT", invoice, "RESIDENCY", null);

    Page<AuditSearchView> byRecord =
        query.search(search("FINANCE", "INVOICE", invoice, null, null));
    assertThat(byRecord.getTotalElements()).isEqualTo(2);
    assertThat(byRecord.getContent().get(0).eventType()).isEqualTo("CHARGE_ADJUSTED");
    assertThat(query.search(search("FINANCE", null, invoice, "PAYMENT_CONFIRMED", actor)))
        .extracting(AuditSearchView::eventType)
        .containsExactly("PAYMENT_CONFIRMED");
    assertThat(query.search(search("RESIDENCY", null, invoice, null, null)).getContent())
        .extracting(AuditSearchView::domain)
        .containsExactly("RESIDENCY");
    assertThat(
            query.search(
                new AuditSearch(
                    Set.of("FINANCE"),
                    null,
                    invoice,
                    null,
                    null,
                    null,
                    Instant.now().plusSeconds(3600),
                    null,
                    0,
                    20)))
        .isEmpty();
  }

  @Test
  @Tag("AC-S2-F17-008-02")
  void aCorrectionPointsToItsOriginalAndCarriesItsContext() {
    UUID actor = UUID.randomUUID();
    String invoice = "INV-" + UUID.randomUUID();
    UUID original = record(actor, "PAYMENT_CONFIRMED", "INVOICE", invoice, "FINANCE", null);
    record(actor, "PAYMENT_REVERSED", "INVOICE", invoice, "FINANCE", original);

    List<AuditSearchView> corrections =
        query
            .search(
                new AuditSearch(
                    Set.of("FINANCE"), null, null, null, null, original, null, null, 0, 20))
            .getContent();

    assertThat(corrections).hasSize(1);
    AuditSearchView reversal = corrections.get(0);
    assertThat(reversal.eventType()).isEqualTo("PAYMENT_REVERSED");
    assertThat(reversal.actorRole()).isEqualTo("FINANCE_STAFF");
    assertThat(reversal.effectiveAt()).isEqualTo(Instant.parse("2026-12-05T00:00:00Z"));
  }

  @Test
  @Tag("AC-S2-F17-008-01")
  void rowsWrittenWithoutContextAreNotInAnyDomainAndTheCriteriaAreChecked() {
    String target = "T-" + UUID.randomUUID();
    tx.executeWithoutResult(status ->
        recorder.record(
            AuditEntry.byUser(UUID.randomUUID(), "OLD_EVENT", "OLD", target, null, Map.of())));

    assertThat(query.search(search("FINANCE", null, target, null, null))).isEmpty();
    assertThatThrownBy(() -> AuditSearch.in(Set.of(), 0, 20))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> AuditSearch.in(Set.of("ACCOUNT"), 0, 20))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new AuditContext("ACCOUNT", null, null, null))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @Tag("AC-S2-F17-008-01")
  void aKeysetBoundaryReturnsOnlyTheRowsAfterItInTheSearchOrder() {
    String invoice = "INV-" + UUID.randomUUID();
    for (int i = 0; i < 5; i++) {
      record(UUID.randomUUID(), "CHARGE_ADJUSTED", "INVOICE", invoice, "FINANCE", null);
    }
    List<AuditSearchView> all =
        query.search(search("FINANCE", "INVOICE", invoice, null, null)).getContent();
    AuditSearchView second = all.get(1);

    Page<AuditSearchView> after =
        query.search(
            search("FINANCE", "INVOICE", invoice, null, null)
                .olderThan(second.occurredAt(), second.id()));
    record(UUID.randomUUID(), "CHARGE_ADJUSTED", "INVOICE", invoice, "FINANCE", null);
    Page<AuditSearchView> afterANewerRow =
        query.search(
            search("FINANCE", "INVOICE", invoice, null, null)
                .olderThan(second.occurredAt(), second.id()));

    assertThat(all).hasSize(5);
    assertThat(after.getContent())
        .extracting(AuditSearchView::id)
        .containsExactlyElementsOf(all.subList(2, 5).stream().map(AuditSearchView::id).toList());
    assertThat(after.getTotalElements()).isEqualTo(3);
    assertThat(afterANewerRow.getContent())
        .extracting(AuditSearchView::id)
        .containsExactlyElementsOf(all.subList(2, 5).stream().map(AuditSearchView::id).toList());
    assertThatThrownBy(() ->
            new AuditSearch(
                Set.of("FINANCE"),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                UUID.randomUUID(),
                0,
                20))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @Tag("AC-S2-F17-008-01")
  void searchSliceMatchesSearchAndDetectsNextWithoutCounting() {
    String invoice = "INV-" + UUID.randomUUID();
    for (int i = 0; i < 3; i++) {
      record(UUID.randomUUID(), "CHARGE_ADJUSTED", "INVOICE", invoice, "FINANCE", null);
    }

    Slice<AuditSearchView> first =
        query.searchSlice(
            new AuditSearch(
                Set.of("FINANCE"), "INVOICE", invoice, null, null, null, null, null, 0, 2));
    AuditSearchView secondRow = first.getContent().get(1);
    Slice<AuditSearchView> rest =
        query.searchSlice(
            new AuditSearch(
                    Set.of("FINANCE"), "INVOICE", invoice, null, null, null, null, null, 0, 2)
                .olderThan(secondRow.occurredAt(), secondRow.id()));

    assertThat(first.getContent()).hasSize(2);
    assertThat(first.hasNext()).isTrue();
    assertThat(rest.getContent()).hasSize(1);
    assertThat(rest.hasNext()).isFalse();
  }

  @Test
  @Tag("AC-S2-F17-008-02")
  void correctionsForBatchesAcrossOriginalsOrdersNewestFirstAndCapsPerOriginal() {
    UUID actor = UUID.randomUUID();
    String invoice = "INV-" + UUID.randomUUID();
    UUID originalA = record(actor, "PAYMENT_CONFIRMED", "INVOICE", invoice, "FINANCE", null);
    UUID originalB = record(actor, "PAYMENT_CONFIRMED", "INVOICE", invoice, "FINANCE", null);
    UUID corr1 = record(actor, "PAYMENT_REVERSED", "INVOICE", invoice, "FINANCE", originalA);
    UUID corr2 = record(actor, "PAYMENT_REVERSED", "INVOICE", invoice, "FINANCE", originalA);
    UUID corr3 = record(actor, "PAYMENT_REVERSED", "INVOICE", invoice, "FINANCE", originalA);
    UUID corrB = record(actor, "CHARGE_ADJUSTED", "INVOICE", invoice, "FINANCE", originalB);
    // Other domain and REJECTED rows must never leak into the FINANCE correction list.
    record(actor, "ROOM_ALLOCATED", "ASSIGNMENT", invoice, "RESIDENCY", originalA);
    tx.executeWithoutResult(status ->
        recorder.recordRejected(
            AuditEntry.byUser(actor, "PAYMENT_REVERSED", "INVOICE", invoice, null, Map.of())
                .withContext(new AuditContext("FINANCE", "FINANCE_STAFF", null, originalA)),
            "denied"));

    Map<UUID, List<AuditCorrectionRef>> capped =
        query.correctionsFor(Set.of("FINANCE"), List.of(originalA, originalB, originalA), 2);

    assertThat(capped.get(originalA))
        .containsExactly(
            new AuditCorrectionRef(originalA, corr3, "FINANCE"),
            new AuditCorrectionRef(originalA, corr2, "FINANCE"));
    assertThat(capped.get(originalA))
        .doesNotContain(new AuditCorrectionRef(originalA, corr1, "FINANCE"));
    assertThat(capped.get(originalB))
        .containsExactly(new AuditCorrectionRef(originalB, corrB, "FINANCE"));
  }

  @Test
  @Tag("AC-S2-F17-008-06")
  void existsChecksSuccessRowsInDomainOnly() {
    UUID actor = UUID.randomUUID();
    String ref = "APP-" + UUID.randomUUID();
    record(actor, "APPEAL_DISMISSED", "APPEAL", ref, "APPLICATION", null);

    assertThat(
            query.exists("APPLICATION", "APPEAL", ref, Set.of("APPEAL_DISMISSED", "APPEAL_UPHELD")))
        .isTrue();
    assertThat(query.exists("APPLICATION", "APPEAL", ref, Set.of("APPEAL_UPHELD"))).isFalse();
    assertThat(query.exists("RESIDENCY", "APPEAL", ref, Set.of("APPEAL_DISMISSED"))).isFalse();
  }

  @Test
  @Tag("AC-S2-F17-008-01")
  @Tag("AC-S2-F17-008-02")
  void auditHistoryPartialIndexesExist() {
    List<String> indexes =
        jdbc.queryForList(
            "SELECT indexname FROM pg_indexes WHERE tablename = 'audit_event'"
                + " AND indexname IN ('ix_audit_event_corrects', 'ix_audit_event_domain_success')"
                + " ORDER BY indexname",
            String.class);
    assertThat(indexes).containsExactly("ix_audit_event_corrects", "ix_audit_event_domain_success");
  }

  private static AuditSearch search(
      String domain, String targetType, String targetId, String eventType, UUID actor) {
    return new AuditSearch(
        Set.of(domain), targetType, targetId, eventType, actor, null, null, null, 0, 20);
  }

  private UUID record(
      UUID actor, String event, String targetType, String targetId, String domain, UUID corrects) {
    AuditEntry entry =
        AuditEntry.byUser(actor, event, targetType, targetId, null, Map.of("ok", true))
            .withContext(
                new AuditContext(
                    domain, "FINANCE_STAFF", Instant.parse("2026-12-05T00:00:00Z"), corrects));
    tx.executeWithoutResult(status -> recorder.record(entry));
    return query
        .search(search(domain, targetType, targetId, event, actor))
        .getContent()
        .get(0)
        .id();
  }
}
