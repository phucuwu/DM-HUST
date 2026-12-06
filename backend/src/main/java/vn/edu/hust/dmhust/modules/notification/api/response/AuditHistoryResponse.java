package vn.edu.hust.dmhust.modules.notification.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import vn.edu.hust.dmhust.modules.notification.application.audithistory.AuditHistoryItem;
import vn.edu.hust.dmhust.modules.notification.application.audithistory.AuditHistoryPage;

/** One page of audit history (S2-F17 contract http-api §3). */
@Schema(name = "AuditHistory")
public record AuditHistoryResponse(
    List<AuditHistoryItem> items, int page, int size, boolean hasMore) {

  public AuditHistoryResponse {
    items = List.copyOf(items);
  }

  public static AuditHistoryResponse from(AuditHistoryPage page) {
    return new AuditHistoryResponse(page.items(), page.page(), page.size(), page.hasMore());
  }
}
