package vn.edu.hust.dmhust.modules.notification.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.notification.api.response.AuditHistoryResponse;
import vn.edu.hust.dmhust.modules.notification.application.audithistory.AuditHistoryQuery;
import vn.edu.hust.dmhust.modules.notification.application.audithistory.ReadAuditHistoryHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;

/** Audit-history review for Finance and Accommodation Staff (S2-F17 contract http-api §3). */
@RestController
@Tag(name = "audit-history-controller")
public class AuditHistoryController {

  private final ReadAuditHistoryHandler read;

  public AuditHistoryController(ReadAuditHistoryHandler read) {
    this.read = read;
  }

  /** Searches FINANCE or ACCOMMODATION audit history within the caller's permissions. */
  @Operation(operationId = "searchAuditHistory", summary = "Search audit history")
  @GetMapping("/api/audit-history")
  // TRACE: US-S2-F17-008 AC-S2-F17-008-01 AC-S2-F17-008-03 AC-S2-F17-008-04
  public ApiResponse<AuditHistoryResponse> search(
      @RequestParam(required = false) String domain,
      @RequestParam(required = false) String recordType,
      @RequestParam(required = false) String recordRef,
      @RequestParam(required = false) String eventType,
      @RequestParam(required = false) UUID actorId,
      @RequestParam(required = false) Instant from,
      @RequestParam(required = false) Instant to,
      PageQuery page) {
    return ApiResponse.ok(
        AuditHistoryResponse.from(
            read.search(
                new AuditHistoryQuery(
                    domain,
                    recordType,
                    recordRef,
                    eventType,
                    actorId,
                    from,
                    to,
                    page.page(),
                    page.size()))));
  }
}
