package vn.edu.hust.dmhust.modules.notification.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import vn.edu.hust.dmhust.modules.notification.application.audithistory.AuditHistoryItem;
import vn.edu.hust.dmhust.modules.notification.application.audithistory.AuditHistoryPage;

/** One page of audit history, newest first (S2-F17 contract http-api §3). */
@Schema(name = "AuditHistory")
public record AuditHistoryResponse(
    List<AuditHistoryItem> items,
    @Schema(description = "Requested page size, 1 to 100.") int size,
    @Schema(description = "Whether more entries may follow.") boolean hasMore,
    @Schema(
            description =
                "Opaque cursor of the next page, null when every matching entry was read.",
            nullable = true)
        String nextCursor) {

  public AuditHistoryResponse {
    items = List.copyOf(items);
  }

  public static AuditHistoryResponse from(AuditHistoryPage page) {
    return new AuditHistoryResponse(page.items(), page.size(), page.hasMore(), page.nextCursor());
  }
}
