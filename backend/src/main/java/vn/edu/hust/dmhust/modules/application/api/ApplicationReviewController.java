package vn.edu.hust.dmhust.modules.application.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.application.api.request.ApproveRequest;
import vn.edu.hust.dmhust.modules.application.api.request.RejectRequest;
import vn.edu.hust.dmhust.modules.application.api.response.ApplicationEvidenceFileResponse;
import vn.edu.hust.dmhust.modules.application.api.response.ApplicationSummaryResponse;
import vn.edu.hust.dmhust.modules.application.api.response.StaffApplicationResponse;
import vn.edu.hust.dmhust.modules.application.application.review.ManageReviewHandler;
import vn.edu.hust.dmhust.modules.application.application.review.ReadApplicationEvidenceHandler;
import vn.edu.hust.dmhust.modules.application.application.review.ReadStaffApplicationHandler;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationStatus;
import vn.edu.hust.dmhust.modules.student.contract.ProfileEvidence.EvidenceContent;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;

/** Staff review of applications (specs/013-s2-applications/contracts/http-api.md, staff). */
@RestController
@RequestMapping("/api/applications")
public class ApplicationReviewController {

  private final ManageReviewHandler reviews;
  private final ReadStaffApplicationHandler reads;
  private final ReadApplicationEvidenceHandler evidence;

  public ApplicationReviewController(
      ManageReviewHandler reviews,
      ReadStaffApplicationHandler reads,
      ReadApplicationEvidenceHandler evidence) {
    this.reviews = reviews;
    this.reads = reads;
    this.evidence = evidence;
  }

  @Operation(operationId = "listApplications", summary = "List applications, oldest first")
  @GetMapping
  public ApiResponse<PageResponse<ApplicationSummaryResponse>> applications(
      @RequestParam(required = false) UUID intakeId,
      @RequestParam(required = false) ApplicationStatus status,
      PageQuery page) {
    return ApiResponse.ok(
        PageResponse.of(
            reads.applications(intakeId, status == null ? null : status.name(), page.pageable()),
            ApplicationSummaryResponse::from));
  }

  @Operation(operationId = "getApplication", summary = "Read an application with its history")
  @GetMapping("/{applicationId}")
  public ApiResponse<StaffApplicationResponse> application(@PathVariable UUID applicationId) {
    return ApiResponse.ok(StaffApplicationResponse.from(reads.application(applicationId)));
  }

  @Operation(
      operationId = "listApplicationEvidence",
      summary = "List the applicant's files the next decision may use")
  @GetMapping("/{applicationId}/evidence")
  public ApiResponse<List<ApplicationEvidenceFileResponse>> evidence(
      @PathVariable UUID applicationId) {
    return ApiResponse.ok(
        evidence.files(applicationId).stream().map(ApplicationEvidenceFileResponse::from).toList());
  }

  @Operation(
      operationId = "getApplicationEvidenceContent",
      summary = "Download one of the applicant's files")
  @GetMapping("/{applicationId}/evidence/{fileId}")
  public ResponseEntity<byte[]> evidenceContent(
      @PathVariable UUID applicationId, @PathVariable UUID fileId) {
    EvidenceContent found = evidence.content(applicationId, fileId);
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(found.contentType()))
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename("evidence-" + fileId).build().toString())
        .header("X-Content-Type-Options", "nosniff")
        .cacheControl(CacheControl.noStore())
        .body(found.content());
  }

  @Operation(operationId = "approveApplication", summary = "Approve an application")
  @PostMapping("/{applicationId}/approve")
  public ApiResponse<StaffApplicationResponse> approve(
      @PathVariable UUID applicationId, @Valid @RequestBody ApproveRequest body) {
    return ApiResponse.ok(
        StaffApplicationResponse.from(
            reviews.approve(applicationId, body.revision(), body.points())));
  }

  @Operation(operationId = "rejectApplication", summary = "Reject an application with a reason")
  @PostMapping("/{applicationId}/reject")
  public ApiResponse<StaffApplicationResponse> reject(
      @PathVariable UUID applicationId, @Valid @RequestBody RejectRequest body) {
    return ApiResponse.ok(
        StaffApplicationResponse.from(
            reviews.reject(applicationId, body.revision(), body.reason())));
  }
}
