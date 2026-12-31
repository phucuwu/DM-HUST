package vn.edu.hust.dmhust.platform.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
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

  /**
   * Rows of two domains recorded at the same instants, with ids on both sides of the sign bit that
   * {@link UUID#compareTo} reads and PostgreSQL does not. {@link AuditQuery#search} is the
   * reference: it reads both domains in one ordered query.
   */
  @Test
  @Tag("AC-S2-F17-008-01")
  void aSliceOfSeveralDomainsPagesInTheSearchOrderAcrossEqualInstants() {
    Instant base = Instant.parse("2001-03-01T00:00:00Z");
    String[] idStarts = {"0", "7", "8", "f"};
    for (int i = 0; i < 24; i++) {
      insertAt(
          base.plusSeconds(i / 8),
          UUID.fromString(idStarts[i % 4] + UUID.randomUUID().toString().substring(1)),
          i % 3 == 0 ? "RESIDENCY" : "APPLICATION",
          "SUCCESS");
    }
    insertAt(base, UUID.randomUUID(), "FINANCE", "SUCCESS");
    insertAt(base, UUID.randomUUID(), "RESIDENCY", "REJECTED");
    insertAt(base.minusSeconds(1), UUID.randomUUID(), "RESIDENCY", "SUCCESS");
    insertAt(base.plusSeconds(3), UUID.randomUUID(), "APPLICATION", "SUCCESS");
    Set<String> both = Set.of("APPLICATION", "RESIDENCY");
    List<UUID> expected = ids(query.search(within(both, base, base.plusSeconds(3), 100)));

    assertThat(expected).hasSize(24);
    for (int size : new int[] {1, 5, 8, 24, 100}) {
      assertThat(walk(within(both, base, base.plusSeconds(3), size)))
          .as("pages of %d", size)
          .containsExactlyElementsOf(expected);
    }
  }

  @Test
  @Tag("AC-S2-F17-008-01")
  void aSliceOfSeveralDomainsIsTheSameWhenOneOfThemHasNoRows() {
    Instant base = Instant.parse("2001-04-01T00:00:00Z");
    for (int i = 0; i < 5; i++) {
      insertAt(base.plusSeconds(i), UUID.randomUUID(), "APPLICATION", "SUCCESS");
    }
    Set<String> both = Set.of("APPLICATION", "RESIDENCY");
    List<UUID> expected = ids(query.search(within(both, base, base.plusSeconds(60), 100)));

    assertThat(expected).hasSize(5);
    assertThat(walk(within(both, base, base.plusSeconds(60), 2)))
        .containsExactlyElementsOf(expected);
    assertThat(query.searchSlice(within(both, base.plusSeconds(60), base.plusSeconds(120), 2)))
        .isEmpty();
  }

  @Test
  @Tag("AC-S2-F17-008-01")
  void everyOtherFilterAndPageOfASliceOfSeveralDomainsMatchesTheSearch() {
    Set<String> both = Set.of("APPLICATION", "RESIDENCY");
    String ref = "REF-" + UUID.randomUUID();
    UUID actor = UUID.randomUUID();
    UUID original = record(actor, "ROOM_ALLOCATED", "ASSIGNMENT", ref, "RESIDENCY", null);
    record(actor, "APPLICATION_APPROVED", "APPLICATION", ref, "APPLICATION", original);
    record(UUID.randomUUID(), "ROOM_ALLOCATED", "ASSIGNMENT", ref, "RESIDENCY", null);
    record(UUID.randomUUID(), "ROOM_ALLOCATED", "ASSIGNMENT", "other", "RESIDENCY", null);

    for (AuditSearch criteria :
        List.of(
            new AuditSearch(both, null, ref, null, null, null, null, null, 0, 2),
            new AuditSearch(both, null, ref, null, null, null, null, null, 1, 2),
            new AuditSearch(both, "ASSIGNMENT", null, null, null, null, null, null, 0, 20),
            new AuditSearch(both, null, null, "ROOM_ALLOCATED", null, null, null, null, 0, 20),
            new AuditSearch(both, null, null, null, actor, null, null, null, 0, 20),
            new AuditSearch(both, null, null, null, null, original, null, null, 0, 20),
            AuditSearch.in(both, 0, 2),
            AuditSearch.in(both, 1, 2))) {
      Page<AuditSearchView> reference = query.search(criteria);
      Slice<AuditSearchView> slice = query.searchSlice(criteria);

      assertThat(reference.getContent()).as("%s", criteria).isNotEmpty();
      assertThat(slice.getContent())
          .as("%s", criteria)
          .containsExactlyElementsOf(reference.getContent());
      assertThat(slice.hasNext()).as("%s", criteria).isEqualTo(reference.hasNext());
    }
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

  private static AuditSearch within(Set<String> domains, Instant from, Instant to, int size) {
    return new AuditSearch(domains, null, null, null, null, null, from, to, 0, size);
  }

  /** Every id of the search, read slice by slice from the last row of the one before. */
  private List<UUID> walk(AuditSearch first) {
    List<UUID> seen = new ArrayList<>();
    Slice<AuditSearchView> slice = query.searchSlice(first);
    seen.addAll(ids(slice));
    while (slice.hasNext()) {
      AuditSearchView last = slice.getContent().get(slice.getNumberOfElements() - 1);
      slice = query.searchSlice(first.olderThan(last.occurredAt(), last.id()));
      seen.addAll(ids(slice));
    }
    return seen;
  }

  private static List<UUID> ids(Slice<AuditSearchView> slice) {
    return slice.getContent().stream().map(AuditSearchView::id).toList();
  }

  private void insertAt(Instant occurredAt, UUID id, String domain, String outcome) {
    jdbc.update(
        "INSERT INTO audit_event (id, occurred_at, actor_type, event_type, target_type, target_id,"
            + " outcome, reason, domain) VALUES (?, ?, 'SYSTEM', 'TIED', 'TIED', 'TIED', ?, 'r', ?)",
        id,
        Timestamp.from(occurredAt),
        outcome,
        domain);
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
