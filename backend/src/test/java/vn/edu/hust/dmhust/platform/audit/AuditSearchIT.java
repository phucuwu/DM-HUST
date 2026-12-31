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

  @Test
  @Tag("AC-S2-F17-008-01")
  void multiDomainSearchSliceMatchesSearchWithTiesOffsetsEmptyBranchAndFilters() {
    String run = UUID.randomUUID().toString();
    UUID actorA = UUID.randomUUID();
    UUID actorB = UUID.randomUUID();
    String targetTypeA = "TT_A_" + run.substring(0, 8);
    String targetTypeB = "TT_B_" + run.substring(0, 8);
    String targetIdShared = "REF-" + run;
    String targetIdOther = "OTHER-" + run;
    String eventShared = "EV_SHARED_" + run;
    String eventAppOnly = "EV_APP_" + run;

    Instant t0 = Instant.parse("2020-01-01T00:00:00Z");
    Instant tieInstant = Instant.parse("2020-01-01T00:10:00Z");
    Instant tNew = Instant.parse("2020-01-01T00:20:00Z");

    UUID idTieAppLow = UUID.randomUUID();
    UUID idTieResMid = UUID.randomUUID();
    UUID idTieFinHigh = UUID.randomUUID();
    UUID idAppOld = UUID.randomUUID();
    UUID idResNew = UUID.randomUUID();
    UUID idAppOnly = UUID.randomUUID();
    UUID idRejected = UUID.randomUUID();
    UUID original = UUID.randomUUID();
    UUID idCorrection = UUID.randomUUID();

    insertAuditRow(
        idAppOld,
        t0,
        actorA,
        eventShared,
        targetTypeA,
        targetIdShared,
        "SUCCESS",
        null,
        "APPLICATION",
        "ACCOMMODATION_STAFF",
        t0,
        null,
        "{\"v\":0}",
        "{\"v\":1}");
    insertAuditRow(
        idTieAppLow,
        tieInstant,
        actorA,
        eventShared,
        targetTypeA,
        targetIdShared,
        "SUCCESS",
        null,
        "APPLICATION",
        "ACCOMMODATION_STAFF",
        tieInstant,
        null,
        null,
        "{\"tie\":\"app\"}");
    insertAuditRow(
        idTieResMid,
        tieInstant,
        actorB,
        eventShared,
        targetTypeB,
        targetIdShared,
        "SUCCESS",
        null,
        "RESIDENCY",
        "ACCOMMODATION_STAFF",
        tieInstant,
        null,
        null,
        "{\"tie\":\"res\"}");
    insertAuditRow(
        idTieFinHigh,
        tieInstant,
        actorA,
        eventShared,
        targetTypeA,
        targetIdShared,
        "SUCCESS",
        null,
        "FINANCE",
        "FINANCE_STAFF",
        tieInstant,
        null,
        null,
        "{\"tie\":\"fin\"}");
    insertAuditRow(
        idResNew,
        tNew,
        actorB,
        eventShared,
        targetTypeB,
        targetIdOther,
        "SUCCESS",
        "note",
        "RESIDENCY",
        "ACCOMMODATION_STAFF",
        tNew,
        null,
        "{\"old\":true}",
        "{\"new\":true}");
    insertAuditRow(
        idAppOnly,
        tNew.minusSeconds(10),
        actorA,
        eventAppOnly,
        targetTypeA,
        targetIdShared,
        "SUCCESS",
        null,
        "APPLICATION",
        "ACCOMMODATION_STAFF",
        tNew,
        null,
        null,
        "{\"only\":1}");
    insertAuditRow(
        idCorrection,
        tNew.minusSeconds(5),
        actorA,
        eventShared,
        targetTypeA,
        targetIdShared,
        "SUCCESS",
        "fix",
        "APPLICATION",
        "ACCOMMODATION_STAFF",
        tNew,
        original,
        null,
        "{\"corr\":true}");
    insertAuditRow(
        idRejected,
        tNew,
        actorA,
        eventShared,
        targetTypeA,
        targetIdShared,
        "REJECTED",
        "denied",
        "RESIDENCY",
        "ACCOMMODATION_STAFF",
        tNew,
        null,
        null,
        "{\"rejected\":true}");

    Set<String> oneDomain = Set.of("APPLICATION");
    Set<String> twoDomains = Set.of("APPLICATION", "RESIDENCY");
    Set<String> threeDomains = Set.of("APPLICATION", "RESIDENCY", "FINANCE");

    // Parity across single-domain, 2-domain, and 3-domain for all offsets (0, 1, 2, 3, 4).
    for (Set<String> domains : List.of(oneDomain, twoDomains, threeDomains)) {
      for (int page = 0; page < 5; page++) {
        assertSliceMatchesPage(
            new AuditSearch(domains, null, null, eventShared, null, null, null, null, page, 2));
      }
    }

    // Empty branch: only APPLICATION has eventAppOnly.
    assertSliceMatchesPage(
        new AuditSearch(twoDomains, null, null, eventAppOnly, null, null, null, null, 0, 2));
    assertSliceMatchesPage(
        new AuditSearch(threeDomains, null, null, eventAppOnly, null, null, null, null, 0, 2));

    // targetType only (UNION ALL path) and targetId only (UNION ALL path).
    assertSliceMatchesPage(
        new AuditSearch(twoDomains, targetTypeA, null, null, null, null, null, null, 0, 2));
    assertSliceMatchesPage(
        new AuditSearch(twoDomains, targetTypeA, null, null, null, null, null, null, 1, 2));
    assertSliceMatchesPage(
        new AuditSearch(threeDomains, null, targetIdShared, null, null, null, null, null, 0, 2));
    assertSliceMatchesPage(
        new AuditSearch(threeDomains, null, targetIdShared, null, null, null, null, null, 2, 2));

    // from (inclusive) and to (exclusive) bounds around the exact tie timestamp.
    Slice<AuditSearchView> onlyTie =
        assertSliceMatchesPage(
            new AuditSearch(
                threeDomains,
                null,
                targetIdShared,
                eventShared,
                null,
                null,
                tieInstant,
                tieInstant.plusSeconds(1),
                0,
                10));
    assertThat(onlyTie.getContent())
        .extracting(AuditSearchView::id)
        .containsExactlyInAnyOrder(idTieAppLow, idTieResMid, idTieFinHigh);

    // Keyset cursor placed on the first row of the tie must return the remaining tied rows.
    AuditSearchView firstTieRow = onlyTie.getContent().get(0);
    Slice<AuditSearchView> afterFirstTie =
        assertSliceMatchesPage(
            new AuditSearch(
                    threeDomains, null, targetIdShared, eventShared, null, null, null, null, 0, 2)
                .olderThan(firstTieRow.occurredAt(), firstTieRow.id()));
    assertThat(afterFirstTie.getContent())
        .extracting(AuditSearchView::id)
        .containsExactly(onlyTie.getContent().get(1).id(), onlyTie.getContent().get(2).id());

    // Selective single-row index fallbacks (targetType + targetId, actor, correctsEventId).
    assertSliceMatchesPage(
        new AuditSearch(
            twoDomains, targetTypeA, targetIdShared, null, null, null, null, null, 0, 2));
    assertSliceMatchesPage(
        new AuditSearch(twoDomains, null, null, eventShared, actorA, null, null, null, 0, 2));
    assertSliceMatchesPage(
        new AuditSearch(twoDomains, null, null, null, null, original, null, null, 0, 2));
  }

  private Slice<AuditSearchView> assertSliceMatchesPage(AuditSearch criteria) {
    Page<AuditSearchView> expected = query.search(criteria);
    Slice<AuditSearchView> actual = query.searchSlice(criteria);
    assertThat(actual.getContent()).isEqualTo(expected.getContent());
    assertThat(actual.hasNext()).isEqualTo(expected.hasNext());
    assertThat(actual.getNumber()).isEqualTo(expected.getNumber());
    assertThat(actual.getSize()).isEqualTo(expected.getSize());
    return actual;
  }

  private void insertAuditRow(
      UUID id,
      Instant occurredAt,
      UUID actorAccountId,
      String eventType,
      String targetType,
      String targetId,
      String outcome,
      String reason,
      String domain,
      String actorRole,
      Instant effectiveAt,
      UUID correctsEventId,
      String oldValuesJson,
      String newValuesJson) {
    jdbc.update(
        "INSERT INTO audit_event ("
            + "id, occurred_at, actor_type, actor_account_id, event_type, target_type, target_id,"
            + " outcome, reason, old_values, new_values, domain, actor_role, effective_at,"
            + " corrects_event_id)"
            + " VALUES (?, ?, 'USER', ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), CAST(? AS jsonb),"
            + " ?, ?, ?, ?)",
        id,
        java.sql.Timestamp.from(occurredAt),
        actorAccountId,
        eventType,
        targetType,
        targetId,
        outcome,
        reason,
        oldValuesJson,
        newValuesJson,
        domain,
        actorRole,
        effectiveAt == null ? null : java.sql.Timestamp.from(effectiveAt),
        correctsEventId);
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
