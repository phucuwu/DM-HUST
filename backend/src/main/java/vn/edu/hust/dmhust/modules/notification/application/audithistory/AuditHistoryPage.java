package vn.edu.hust.dmhust.modules.notification.application.audithistory;

import java.util.List;

/**
 * One page of audit history. For the accommodation domain the page is filled after the scope check,
 * so there is no exact total: {@code hasMore} says whether more entries may follow.
 */
public record AuditHistoryPage(List<AuditHistoryItem> items, int page, int size, boolean hasMore) {

  public AuditHistoryPage {
    items = List.copyOf(items);
  }
}
