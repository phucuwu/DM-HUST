package vn.edu.hust.dmhust.modules.notification.application.audithistory;

import java.util.List;

/**
 * One page of audit history. The accommodation domain is filtered after the scope check, so there
 * is no exact total: {@code nextCursor} continues exactly where this page stopped reading, and is
 * {@code null} once every matching entry has been read. A page may hold fewer than {@code size}
 * items (even none) while {@code nextCursor} is set, when the read limit was reached first. {@code
 * gaps} describe the searched record, not the page: every page of one search holds the same gaps.
 */
public record AuditHistoryPage(
    List<AuditHistoryItem> items, List<AuditGap> gaps, int size, String nextCursor) {

  public AuditHistoryPage {
    items = List.copyOf(items);
    gaps = List.copyOf(gaps);
  }

  public boolean hasMore() {
    return nextCursor != null;
  }
}
