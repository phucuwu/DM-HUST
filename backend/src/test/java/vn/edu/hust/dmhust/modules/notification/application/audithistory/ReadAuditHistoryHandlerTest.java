package vn.edu.hust.dmhust.modules.notification.application.audithistory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.SliceImpl;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.notification.application.port.read.RecordOutcomeReadRepository;
import vn.edu.hust.dmhust.modules.notification.application.port.read.RecordOutcomeRow;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationAuditScope;
import vn.edu.hust.dmhust.platform.audit.AuditQuery;
import vn.edu.hust.dmhust.platform.audit.AuditQuery.AuditCorrectionRef;
import vn.edu.hust.dmhust.platform.audit.AuditSearch;
import vn.edu.hust.dmhust.platform.audit.AuditSearchView;

/** Regression tests ensuring audit-history reads batch corrections and skip redundant counts. */
class ReadAuditHistoryHandlerTest {

  private final AuditQuery audit = mock(AuditQuery.class);
  private final Permissions permissions = mock(Permissions.class);
  private final IdentityQueries identity = mock(IdentityQueries.class);
  private final RecordOutcomeReadRepository outcomes = mock(RecordOutcomeReadRepository.class);

  @Test
  @Tag("AC-S2-F17-008-01")
  @Tag("AC-S2-F17-008-02")
  void financePageOf100ItemsUsesOneSliceAndOneBatchedCorrectionQuery() {
    ReadAuditHistoryHandler handler =
        new ReadAuditHistoryHandler(audit, permissions, identity, List.of(), outcomes);
    List<AuditSearchView> rows = new ArrayList<>();
    Instant base = Instant.parse("2026-12-01T00:00:00Z");
    for (int i = 0; i < 100; i++) {
      rows.add(view(UUID.randomUUID(), "FINANCE", base.minusSeconds(i), null));
    }
    UUID firstId = rows.get(0).id();
    UUID corrNewest = UUID.randomUUID();
    UUID corrOlder = UUID.randomUUID();
    when(audit.searchSlice(any(AuditSearch.class)))
        .thenReturn(new SliceImpl<>(rows, PageRequest.of(0, 100), true));
    when(audit.correctionsFor(eq(Set.of("FINANCE")), any(), eq(100)))
        .thenReturn(
            Map.of(
                firstId,
                List.of(
                    new AuditCorrectionRef(firstId, corrNewest, "FINANCE"),
                    new AuditCorrectionRef(firstId, corrOlder, "FINANCE"))));

    AuditHistoryPage page =
        handler.search(
            new AuditHistoryQuery("FINANCE", null, null, null, null, null, null, null, 100));

    assertThat(page.items()).hasSize(100);
    assertThat(page.hasMore()).isTrue();
    assertThat(page.items().get(0).correctedBy()).containsExactly(corrNewest, corrOlder);
    assertThat(page.items().get(1).correctedBy()).isEmpty();
    verify(audit, times(1)).searchSlice(any(AuditSearch.class));
    verify(audit, times(1))
        .correctionsFor(Set.of("FINANCE"), rows.stream().map(AuditSearchView::id).toList(), 100);
    verify(audit, never()).search(any(AuditSearch.class));
  }

  @Test
  @Tag("AC-S2-F17-008-01")
  @Tag("AC-S2-F17-008-02")
  void emptyPageSkipsCorrectionLookup() {
    ReadAuditHistoryHandler handler =
        new ReadAuditHistoryHandler(audit, permissions, identity, List.of(), outcomes);
    when(audit.searchSlice(any(AuditSearch.class)))
        .thenReturn(new SliceImpl<>(List.of(), PageRequest.of(0, 20), false));

    AuditHistoryPage page =
        handler.search(
            new AuditHistoryQuery("FINANCE", null, null, null, null, null, null, null, 20));

    assertThat(page.items()).isEmpty();
    assertThat(page.hasMore()).isFalse();
    verify(audit, times(1))
        .searchSlice(
            new AuditSearch(Set.of("FINANCE"), null, null, null, null, null, null, null, 0, 20));
    verify(audit, never()).correctionsFor(any(), any(), anyInt());
    verify(audit, never()).search(any(AuditSearch.class));
  }

  @Test
  @Tag("AC-S2-F17-008-04")
  @Tag("AC-S2-F17-008-06")
  void accommodationFiltersBatchedCorrectionsAndChecksGapsWithExists() {
    UUID staff = UUID.randomUUID();
    CurrentAccount session = mock(CurrentAccount.class);
    when(session.accountId()).thenReturn(staff);
    when(identity.current()).thenReturn(Optional.of(session));

    UUID entryId = UUID.randomUUID();
    UUID allowedCorrection = UUID.randomUUID();
    UUID hiddenCorrection = UUID.randomUUID();
    AccommodationAuditScope appScope =
        new AccommodationAuditScope() {
          @Override
          public String domain() {
            return "APPLICATION";
          }

          @Override
          public Set<UUID> inScope(UUID staffAccountId, java.util.Collection<UUID> entryIds) {
            return entryIds.stream()
                .filter(id -> id.equals(entryId) || id.equals(allowedCorrection))
                .collect(java.util.stream.Collectors.toSet());
          }

          @Override
          public boolean recordInScope(UUID staffAccountId, String recordType, String recordRef) {
            return true;
          }
        };
    ReadAuditHistoryHandler handler =
        new ReadAuditHistoryHandler(audit, permissions, identity, List.of(appScope), outcomes);

    AuditSearchView entry =
        view(entryId, "APPLICATION", Instant.parse("2026-12-01T00:00:00Z"), null);
    when(audit.searchSlice(any(AuditSearch.class)))
        .thenReturn(new SliceImpl<>(List.of(entry), PageRequest.of(0, 100), false));
    when(audit.correctionsFor(
            eq(Set.of("APPLICATION", "RESIDENCY")), eq(List.of(entryId)), eq(100)))
        .thenReturn(
            Map.of(
                entryId,
                List.of(
                    new AuditCorrectionRef(entryId, allowedCorrection, "APPLICATION"),
                    new AuditCorrectionRef(entryId, hiddenCorrection, "APPLICATION"))));
    when(outcomes.outcomes(eq(Set.of("APPLICATION", "RESIDENCY")), eq("APPEAL"), eq("A-1"), any()))
        .thenReturn(
            List.of(new RecordOutcomeRow("APPEAL_DECIDED", Instant.parse("2026-12-01T01:00:00Z"))));
    when(audit.exists("APPLICATION", "APPEAL", "A-1", Set.of("APPEAL_DISMISSED", "APPEAL_UPHELD")))
        .thenReturn(false);

    AuditHistoryPage page =
        handler.search(
            new AuditHistoryQuery(
                "ACCOMMODATION", "APPEAL", "A-1", null, null, null, null, null, 20));

    verify(permissions).require(Operation.ACCOMMODATION_AUDIT_READ);
    // Accommodation always reads CHUNK (100) rows per round.
    verify(audit, times(1))
        .searchSlice(
            new AuditSearch(
                Set.of("APPLICATION", "RESIDENCY"),
                "APPEAL",
                "A-1",
                null,
                null,
                null,
                null,
                null,
                0,
                100));
    assertThat(page.items()).hasSize(1);
    assertThat(page.items().get(0).correctedBy()).containsExactly(allowedCorrection);
    assertThat(page.gaps()).hasSize(1);
    verify(audit, times(1))
        .exists("APPLICATION", "APPEAL", "A-1", Set.of("APPEAL_DISMISSED", "APPEAL_UPHELD"));
    verify(audit, never()).search(any(AuditSearch.class));
  }

  private static AuditSearchView view(
      UUID id, String domain, Instant occurredAt, UUID correctsEventId) {
    return new AuditSearchView(
        id,
        occurredAt,
        domain,
        "CHARGE_ADJUSTED",
        UUID.randomUUID(),
        "FINANCE_STAFF",
        occurredAt,
        "INVOICE",
        "INV-1",
        null,
        correctsEventId,
        Map.of(),
        Map.of());
  }
}
