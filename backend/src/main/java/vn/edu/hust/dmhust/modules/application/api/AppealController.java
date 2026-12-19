package vn.edu.hust.dmhust.modules.application.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.application.api.request.DismissRequest;
import vn.edu.hust.dmhust.modules.application.api.request.UpholdRequest;
import vn.edu.hust.dmhust.modules.application.api.response.AppealResponse;
import vn.edu.hust.dmhust.modules.application.application.appeal.ManageAppealHandler;
import vn.edu.hust.dmhust.modules.application.application.review.ReadStaffApplicationHandler;
import vn.edu.hust.dmhust.modules.application.domain.AppealStatus;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;

/** Staff decisions on appeals (specs/013-s2-applications/contracts/http-api.md, staff). */
@RestController
@RequestMapping("/api/appeals")
public class AppealController {

  private final ManageAppealHandler appeals;
  private final ReadStaffApplicationHandler reads;

  public AppealController(ManageAppealHandler appeals, ReadStaffApplicationHandler reads) {
    this.appeals = appeals;
    this.reads = reads;
  }

  @Operation(operationId = "listAppeals", summary = "List appeals, oldest first")
  @GetMapping
  public ApiResponse<PageResponse<AppealResponse>> appeals(
      @RequestParam(required = false) AppealStatus status, PageQuery page) {
    return ApiResponse.ok(
        PageResponse.of(
            reads.appeals(status == null ? null : status.name(), page.pageable()),
            AppealResponse::from));
  }

  @Operation(operationId = "upholdAppeal", summary = "Uphold an appeal and approve the application")
  @PostMapping("/{appealId}/uphold")
  public ApiResponse<AppealResponse> uphold(
      @PathVariable UUID appealId, @Valid @RequestBody UpholdRequest body) {
    return ApiResponse.ok(
        AppealResponse.from(appeals.uphold(appealId, body.decisionNote(), body.points())));
  }

  @Operation(operationId = "dismissAppeal", summary = "Dismiss an appeal")
  @PostMapping("/{appealId}/dismiss")
  public ApiResponse<AppealResponse> dismiss(
      @PathVariable UUID appealId, @Valid @RequestBody DismissRequest body) {
    return ApiResponse.ok(AppealResponse.from(appeals.dismiss(appealId, body.decisionNote())));
  }
}
