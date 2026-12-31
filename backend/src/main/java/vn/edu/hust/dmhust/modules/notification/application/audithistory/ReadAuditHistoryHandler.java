package vn.edu.hust.dmhust.modules.notification.application.audithistory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.notification.application.port.read.RecordOutcomeReadRepository;
import vn.edu.hust.dmhust.modules.notification.application.port.read.RecordOutcomeRow;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationAuditScope;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeKind;
import vn.edu.hust.dmhust.platform.audit.AuditQuery;
import vn.edu.hust.dmhust.platform.audit.AuditQuery.AuditCorrectionRef;
import vn.edu.hust.dmhust.platform.audit.AuditSearch;
import vn.edu.hust.dmhust.platform.audit.AuditSearchView;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;
import vn.edu.hust.dmhust.platform.web.PageQuery;

/**
 * The audit-history review of 2.08 (US-S2-F17-008). Finance Staff see every financial entry of the
 * dormitory; Accommodation Staff see 2.04 and 2.05 entries only when that process's scope check
 * accepts them (2.05 record 02 L-9). Linked corrections are shown only when the caller may see them
 * too. Credentials, receipt files and profile files never leave.
 *
 * <p>Paging is by keyset cursor: the cursor names the last row read, in scope or not, so a page
 * that fills in the middle of a chunk resumes on the next row, and an entry recorded between two
 * requests neither repeats nor skips one.
 *
 * <p>A search for one record ({@code recordType} and {@code recordRef}) also marks its gaps (P-08):
 * each outcome kind 2.08 holds a notice of for the record, whose declared audit event type has no
 * entry of the record in the reviewed domains ({@link AuditDeclarations}). The actor and time
 * filters do not narrow the gaps; an event-type filter keeps the gaps that type would document.
 * Accommodation gaps are shown only for a record the source's scope check accepts.
 */
@Service
@Transactional(readOnly = true)
public class ReadAuditHistoryHandler {

  /** Underlying chunks read at most to fill one page (research R-07). */
  static final int MAX_ROUNDS = 5;

  /** Rows per underlying chunk. */
  static final int CHUNK = PageQuery.MAX_SIZE;

  /** Corrections listed at most per entry. */
  static final int MAX_CORRECTIONS = PageQuery.MAX_SIZE;

  private static final Set<String> FINANCE_DOMAINS = Set.of("FINANCE");
  private static final Set<String> ACCOMMODATION_DOMAINS = Set.of("APPLICATION", "RESIDENCY");

  private final AuditQuery audit;
  private final Permissions permissions;
  private final IdentityQueries identity;
  private final Map<String, AccommodationAuditScope> scopes;
  private final RecordOutcomeReadRepository outcomes;

  public ReadAuditHistoryHandler(
      AuditQuery audit,
      Permissions permissions,
      IdentityQueries identity,
      List<AccommodationAuditScope> scopes,
      RecordOutcomeReadRepository outcomes) {
    this.audit = audit;
    this.outcomes = outcomes;
    this.permissions = permissions;
    this.identity = identity;
    this.scopes =
        scopes.stream()
            .collect(Collectors.toUnmodifiableMap(AccommodationAuditScope::domain, scope -> scope));
  }

  // TRACE: US-S2-F15-010 AC-S2-F15-010-04 BR-S2-NOT-02
  // TRACE: US-S2-F17-008 AC-S2-F17-008-01 AC-S2-F17-008-02 AC-S2-F17-008-03
  // TRACE: US-S2-F17-008 AC-S2-F17-008-04 AC-S2-F17-008-05
  // TRACE: US-S2-F17-008 AC-S2-F17-008-06
  public AuditHistoryPage search(AuditHistoryQuery query) {
    String domain = query.domain() == null ? "" : query.domain().toUpperCase(Locale.ROOT);
    return switch (domain) {
      case "FINANCE" -> {
        permissions.require(Operation.FINANCE_AUDIT_READ);
        yield read(FINANCE_DOMAINS, query, new FinanceVisibility(), record -> true);
      }
      case "ACCOMMODATION" -> {
        permissions.require(Operation.ACCOMMODATION_AUDIT_READ);
        UUID staff = identity.current().orElseThrow(DomainException::notFound).accountId();
        yield read(
            ACCOMMODATION_DOMAINS,
            query,
            new ScopeVisibility(staff),
            source -> recordInScope(staff, source, query));
      }
      default ->
          throw DomainException.validation(
              List.of(
                  new ValidationError(
                      "domain", "INVALID_VALUE", "domain must be FINANCE or ACCOMMODATION")));
    };
  }

  /**
   * Reads chunks after the cursor's row, keeping the rows the caller may see, until the page is
   * full, the rows run out or {@link #MAX_ROUNDS} chunks were read. The next cursor names the last
   * row looked at, in scope or not, so reading resumes on the row after it.
   */
  // TRACE: US-S2-F17-008 AC-S2-F17-008-01 AC-S2-F17-008-04
  private AuditHistoryPage read(
      Set<String> domains, AuditHistoryQuery query, Visibility visible, RecordScope recordScope) {
    int size = size(query.size());
    int chunkSize = visible.chunkSize(size);
    AuditCursor boundary = AuditCursor.decode(query.cursor());
    List<AuditSearchView> shown = new ArrayList<>();
    boolean more = false;
    for (int round = 0; round < MAX_ROUNDS && shown.size() < size; round++) {
      AuditSearch criteria = criteria(domains, query, chunkSize);
      if (boundary != null) {
        criteria = criteria.olderThan(boundary.occurredAt(), boundary.id());
      }
      Slice<AuditSearchView> chunk = audit.searchSlice(criteria);
      List<AuditSearchView> rows = chunk.getContent();
      Set<UUID> allowed = rows.isEmpty() ? Set.of() : visible.of(rows);
      int read = 0;
      for (AuditSearchView row : rows) {
        if (shown.size() == size) {
          break;
        }
        read++;
        boundary = new AuditCursor(row.occurredAt(), row.id());
        if (allowed.contains(row.id())) {
          shown.add(row);
        }
      }
      more = read < rows.size() || chunk.hasNext();
      if (!more) {
        break;
      }
    }
    String next = more && boundary != null ? boundary.encode() : null;
    return new AuditHistoryPage(
        items(domains, shown, visible), gaps(domains, query, recordScope), size, next);
  }

  /**
   * The outcomes of the searched record without their declared entry (P-08); none unless the search
   * names one record. Only the kinds the event-type filter would document, if there is one.
   */
  // TRACE: US-S2-F17-008 AC-S2-F17-008-06
  private List<AuditGap> gaps(Set<String> domains, AuditHistoryQuery query, RecordScope scope) {
    String recordType = blankToNull(query.recordType());
    String recordRef = blankToNull(query.recordRef());
    if (recordType == null || recordRef == null) {
      return List.of();
    }
    Set<String> kinds = AuditDeclarations.declaredKinds(domains);
    List<AuditGap> gaps = new ArrayList<>();
    for (RecordOutcomeRow outcome : outcomes.outcomes(domains, recordType, recordRef, kinds)) {
      Optional<NoticeKind> kind =
          Arrays.stream(NoticeKind.values())
              .filter(k -> k.name().equals(outcome.kind()))
              .findFirst();
      if (kind.isEmpty()) {
        continue;
      }
      String domain = kind.get().source().name();
      SortedSet<String> expected = AuditDeclarations.documenting(kind.get());
      if (query.eventType() != null && !expected.contains(query.eventType())) {
        continue;
      }
      if (!scope.accepts(domain) || documented(domain, recordType, recordRef, expected)) {
        continue;
      }
      gaps.add(
          new AuditGap(
              domain,
              outcome.kind(),
              List.copyOf(expected),
              recordType,
              recordRef,
              outcome.firstRecordedAt()));
    }
    return gaps;
  }

  /** Whether the record has an entry of one of {@code types} in {@code domain}. */
  private boolean documented(
      String domain, String recordType, String recordRef, Set<String> types) {
    return audit.exists(domain, recordType, recordRef, types);
  }

  /** The source's scope check of the searched record; no check means not in scope. */
  private boolean recordInScope(UUID staff, String domain, AuditHistoryQuery query) {
    AccommodationAuditScope scope = scopes.get(domain);
    return scope != null && scope.recordInScope(staff, query.recordType(), query.recordRef());
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value;
  }

  /** The items, with links only to entries the caller may see (no existence leak). */
  // TRACE: US-S2-F17-008 AC-S2-F17-008-02 AC-S2-F17-008-04 AC-S2-F17-008-05
  private List<AuditHistoryItem> items(
      Set<String> domains, List<AuditSearchView> shown, Visibility visible) {
    if (shown.isEmpty()) {
      return List.of();
    }
    List<UUID> shownIds = shown.stream().map(AuditSearchView::id).toList();
    Map<UUID, List<AuditCorrectionRef>> corrections =
        audit.correctionsFor(domains, shownIds, MAX_CORRECTIONS);
    List<AuditCorrectionRef> allCorrections = new ArrayList<>();
    Set<UUID> originals = new HashSet<>();
    for (AuditSearchView view : shown) {
      allCorrections.addAll(corrections.getOrDefault(view.id(), List.of()));
      if (view.correctsEventId() != null) {
        originals.add(view.correctsEventId());
      }
    }
    Set<UUID> visibleCorrections =
        allCorrections.isEmpty() ? Set.of() : visible.ofCorrections(allCorrections);
    Set<UUID> visibleOriginals = originals.isEmpty() ? Set.of() : visible.ofIds(originals);
    return shown.stream()
        .map(view ->
            new AuditHistoryItem(
                view.id(),
                view.domain(),
                view.eventType(),
                view.actorAccountId(),
                view.actorRole(),
                view.occurredAt(),
                view.effectiveAt(),
                view.targetType(),
                view.targetId(),
                new AuditHistoryItem.Changes(
                    AuditValues.withoutProtected(view.oldValues()),
                    AuditValues.withoutProtected(view.newValues())),
                view.reason(),
                view.correctsEventId() != null && visibleOriginals.contains(view.correctsEventId())
                    ? view.correctsEventId()
                    : null,
                corrections.getOrDefault(view.id(), List.of()).stream()
                    .map(AuditCorrectionRef::id)
                    .filter(visibleCorrections::contains)
                    .toList()))
        .toList();
  }

  private static int size(Integer size) {
    if (size == null) {
      return PageQuery.DEFAULT_SIZE;
    }
    if (size < 1 || size > PageQuery.MAX_SIZE) {
      throw DomainException.validation(
          List.of(
              new ValidationError(
                  "size", "OUT_OF_RANGE", "Must be between 1 and " + PageQuery.MAX_SIZE + ".")));
    }
    return size;
  }

  private static AuditSearch criteria(Set<String> domains, AuditHistoryQuery query, int chunkSize) {
    return new AuditSearch(
        domains,
        query.recordType(),
        query.recordRef(),
        query.eventType(),
        query.actorId(),
        null,
        query.from(),
        query.to(),
        0,
        chunkSize);
  }

  /** Whether the caller may learn of a gap of the searched record in a domain. */
  @FunctionalInterface
  private interface RecordScope {
    boolean accepts(String domain);
  }

  /** Which entries the caller may see. */
  private interface Visibility {

    /** Underlying chunk size to fetch per round for a page of {@code pageSize}. */
    default int chunkSize(int pageSize) {
      return CHUNK;
    }

    /** The ids of {@code views} the caller may see. */
    Set<UUID> of(List<AuditSearchView> views);

    /** The ids of {@code corrections} the caller may see. */
    Set<UUID> ofCorrections(List<AuditCorrectionRef> corrections);

    /** The ids the caller may see, of entries known only by id. */
    Set<UUID> ofIds(Collection<UUID> ids);
  }

  /** Finance Staff see every FINANCE entry; the rows and corrections are read from FINANCE only. */
  private static final class FinanceVisibility implements Visibility {

    @Override
    public int chunkSize(int pageSize) {
      return pageSize;
    }

    @Override
    public Set<UUID> of(List<AuditSearchView> views) {
      return views.stream().map(AuditSearchView::id).collect(Collectors.toSet());
    }

    @Override
    public Set<UUID> ofCorrections(List<AuditCorrectionRef> corrections) {
      return corrections.stream().map(AuditCorrectionRef::id).collect(Collectors.toSet());
    }

    @Override
    public Set<UUID> ofIds(Collection<UUID> ids) {
      return Set.copyOf(ids);
    }
  }

  /** The scope check of each entry's domain decides; no check means not in scope. */
  private final class ScopeVisibility implements Visibility {

    private final UUID staff;

    ScopeVisibility(UUID staff) {
      this.staff = staff;
    }

    @Override
    public Set<UUID> of(List<AuditSearchView> views) {
      Map<String, List<UUID>> byDomain = new LinkedHashMap<>();
      for (AuditSearchView view : views) {
        byDomain.computeIfAbsent(view.domain(), d -> new ArrayList<>()).add(view.id());
      }
      return allowedIn(byDomain);
    }

    @Override
    public Set<UUID> ofCorrections(List<AuditCorrectionRef> corrections) {
      Map<String, List<UUID>> byDomain = new LinkedHashMap<>();
      for (AuditCorrectionRef ref : corrections) {
        byDomain.computeIfAbsent(ref.domain(), d -> new ArrayList<>()).add(ref.id());
      }
      return allowedIn(byDomain);
    }

    private Set<UUID> allowedIn(Map<String, List<UUID>> byDomain) {
      Set<UUID> allowed = new HashSet<>();
      byDomain.forEach((domain, ids) -> {
        AccommodationAuditScope scope = scopes.get(domain);
        if (scope != null) {
          allowed.addAll(scope.inScope(staff, ids));
        }
      });
      return allowed;
    }

    @Override
    public Set<UUID> ofIds(Collection<UUID> ids) {
      Set<UUID> allowed = new HashSet<>();
      for (AccommodationAuditScope scope : scopes.values()) {
        allowed.addAll(scope.inScope(staff, ids));
      }
      allowed.retainAll(ids);
      return allowed;
    }
  }
}
