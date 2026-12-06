package vn.edu.hust.dmhust.modules.notification.application.audithistory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationAuditScope;
import vn.edu.hust.dmhust.platform.audit.AuditQuery;
import vn.edu.hust.dmhust.platform.audit.AuditSearch;
import vn.edu.hust.dmhust.platform.audit.AuditSearchView;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * The audit-history review of 2.08 (US-S2-F17-008). Finance Staff see every financial entry of the
 * dormitory; Accommodation Staff see 2.04 and 2.05 entries only when that process's scope check
 * accepts them (2.05 record 02 L-9). Credentials, receipt files and profile files never leave.
 */
@Service
@Transactional(readOnly = true)
public class ReadAuditHistoryHandler {

  /** Underlying pages read at most to fill one accommodation page (research R-07). */
  static final int MAX_ROUNDS = 5;

  private static final Set<String> ACCOMMODATION_DOMAINS = Set.of("APPLICATION", "RESIDENCY");

  private final AuditQuery audit;
  private final Permissions permissions;
  private final IdentityQueries identity;
  private final Map<String, AccommodationAuditScope> scopes;

  public ReadAuditHistoryHandler(
      AuditQuery audit,
      Permissions permissions,
      IdentityQueries identity,
      List<AccommodationAuditScope> scopes) {
    this.audit = audit;
    this.permissions = permissions;
    this.identity = identity;
    this.scopes =
        scopes.stream()
            .collect(Collectors.toUnmodifiableMap(AccommodationAuditScope::domain, scope -> scope));
  }

  // TRACE: US-S2-F17-008 AC-S2-F17-008-01 AC-S2-F17-008-02 AC-S2-F17-008-03
  // TRACE: US-S2-F17-008 AC-S2-F17-008-04 AC-S2-F17-008-05
  public AuditHistoryPage search(AuditHistoryQuery query) {
    String domain = query.domain() == null ? "" : query.domain().toUpperCase(Locale.ROOT);
    return switch (domain) {
      case "FINANCE" -> {
        permissions.require(Operation.FINANCE_AUDIT_READ);
        Page<AuditSearchView> page = audit.search(criteria(Set.of("FINANCE"), query, query.page()));
        yield new AuditHistoryPage(
            page.getContent().stream().map(this::item).toList(),
            query.page(),
            query.size(),
            page.hasNext());
      }
      case "ACCOMMODATION" -> {
        permissions.require(Operation.ACCOMMODATION_AUDIT_READ);
        yield accommodation(query);
      }
      default ->
          throw DomainException.validation(
              List.of(
                  new ValidationError(
                      "domain", "INVALID_VALUE", "domain must be FINANCE or ACCOMMODATION")));
    };
  }

  /** Fills the page with in-scope entries, reading at most {@link #MAX_ROUNDS} pages. */
  private AuditHistoryPage accommodation(AuditHistoryQuery query) {
    UUID staff = identity.current().orElseThrow(DomainException::notFound).accountId();
    List<AuditHistoryItem> visible = new ArrayList<>();
    int underlying = query.page() * MAX_ROUNDS;
    boolean more = false;
    for (int round = 0; round < MAX_ROUNDS && visible.size() < query.size(); round++) {
      Page<AuditSearchView> page =
          audit.search(criteria(ACCOMMODATION_DOMAINS, query, underlying + round));
      Set<UUID> allowed = inScope(staff, page.getContent());
      for (AuditSearchView view : page.getContent()) {
        if (allowed.contains(view.id()) && visible.size() < query.size()) {
          visible.add(item(view));
        }
      }
      more = page.hasNext();
      if (!more) {
        break;
      }
    }
    return new AuditHistoryPage(visible, query.page(), query.size(), more);
  }

  /** The ids accepted by the scope check of each entry's domain; no check means not in scope. */
  private Set<UUID> inScope(UUID staff, List<AuditSearchView> views) {
    Map<String, List<UUID>> byDomain = new LinkedHashMap<>();
    for (AuditSearchView view : views) {
      byDomain.computeIfAbsent(view.domain(), d -> new ArrayList<>()).add(view.id());
    }
    Set<UUID> allowed = new java.util.HashSet<>();
    byDomain.forEach((domain, ids) -> {
      AccommodationAuditScope scope = scopes.get(domain);
      if (scope != null) {
        allowed.addAll(scope.inScope(staff, ids));
      }
    });
    return allowed;
  }

  private AuditHistoryItem item(AuditSearchView view) {
    List<UUID> correctedBy =
        audit
            .search(
                new AuditSearch(
                    Set.of(view.domain()), null, null, null, null, view.id(), null, null, 0, 20))
            .getContent()
            .stream()
            .map(AuditSearchView::id)
            .toList();
    return new AuditHistoryItem(
        view.id(),
        view.domain(),
        view.eventType(),
        view.actorAccountId(),
        view.actorRole(),
        view.occurredAt(),
        view.effectiveAt(),
        view.targetType(),
        view.targetId(),
        AuditValues.withoutProtected(view.oldValues()),
        AuditValues.withoutProtected(view.newValues()),
        view.reason(),
        view.correctsEventId(),
        correctedBy);
  }

  private static AuditSearch criteria(Set<String> domains, AuditHistoryQuery query, int page) {
    return new AuditSearch(
        domains,
        query.recordType(),
        query.recordRef(),
        query.eventType(),
        query.actorId(),
        null,
        query.from(),
        query.to(),
        page,
        query.size());
  }
}
