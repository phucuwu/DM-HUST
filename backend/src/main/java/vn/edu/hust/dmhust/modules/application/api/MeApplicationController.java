package vn.edu.hust.dmhust.modules.application.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.application.api.request.EditApplicationRequest;
import vn.edu.hust.dmhust.modules.application.api.request.FileAppealForm;
import vn.edu.hust.dmhust.modules.application.api.request.FileAppealRequest;
import vn.edu.hust.dmhust.modules.application.api.request.SubmitApplicationRequest;
import vn.edu.hust.dmhust.modules.application.api.request.WithdrawApplicationRequest;
import vn.edu.hust.dmhust.modules.application.api.response.OwnApplicationResponse;
import vn.edu.hust.dmhust.modules.application.application.appeal.ManageAppealHandler;
import vn.edu.hust.dmhust.modules.application.application.application.ManageApplicationHandler;
import vn.edu.hust.dmhust.modules.application.application.application.ReadApplicationHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;

/** The student's own applications (specs/013-s2-applications/contracts/http-api.md, student). */
@RestController
@RequestMapping("/api/me/applications")
public class MeApplicationController {

  private final ManageApplicationHandler applications;
  private final ReadApplicationHandler readApplications;
  private final ManageAppealHandler appeals;

  public MeApplicationController(
      ManageApplicationHandler applications,
      ReadApplicationHandler readApplications,
      ManageAppealHandler appeals) {
    this.applications = applications;
    this.readApplications = readApplications;
    this.appeals = appeals;
  }

  @Operation(operationId = "submitApplication", summary = "Apply to an open intake")
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<OwnApplicationResponse> submit(
      @Valid @RequestBody SubmitApplicationRequest body) {
    return ApiResponse.ok(
        OwnApplicationResponse.from(
            applications.submit(body.intakeId(), body.input(), body.declarationAccepted())));
  }

  @Operation(operationId = "myApplications", summary = "List my applications, newest first")
  @GetMapping
  public ApiResponse<PageResponse<OwnApplicationResponse>> applications(PageQuery page) {
    return ApiResponse.ok(
        PageResponse.of(
            readApplications.ownApplications(page.pageable()), OwnApplicationResponse::from));
  }

  @Operation(operationId = "myApplication", summary = "Read one of my applications")
  @GetMapping("/{applicationId}")
  public ApiResponse<OwnApplicationResponse> application(@PathVariable UUID applicationId) {
    return ApiResponse.ok(
        OwnApplicationResponse.from(readApplications.ownApplication(applicationId)));
  }

  @Operation(operationId = "editApplication", summary = "Edit my application before closure")
  @PatchMapping("/{applicationId}")
  public ApiResponse<OwnApplicationResponse> edit(
      @PathVariable UUID applicationId, @Valid @RequestBody EditApplicationRequest body) {
    return ApiResponse.ok(
        OwnApplicationResponse.from(
            applications.edit(applicationId, body.revision(), body.input())));
  }

  @Operation(operationId = "withdrawApplication", summary = "Withdraw my application")
  @PostMapping("/{applicationId}/withdraw")
  public ApiResponse<OwnApplicationResponse> withdraw(
      @PathVariable UUID applicationId, @Valid @RequestBody WithdrawApplicationRequest body) {
    return ApiResponse.ok(
        OwnApplicationResponse.from(
            applications.withdraw(applicationId, body.revision(), body.reason())));
  }

  @Operation(operationId = "fileAppeal", summary = "Appeal the rejection of my application")
  @PostMapping(value = "/{applicationId}/appeals", consumes = MediaType.APPLICATION_JSON_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<OwnApplicationResponse> appeal(
      @PathVariable UUID applicationId, @Valid @RequestBody FileAppealRequest body) {
    return ApiResponse.ok(
        OwnApplicationResponse.from(appeals.file(applicationId, body.reason(), List.of())));
  }

  /** The same command with files (008-02). */
  @Operation(operationId = "fileAppealWithFiles", summary = "Appeal a rejection, with files")
  @PostMapping(value = "/{applicationId}/appeals", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<OwnApplicationResponse> appealWithFiles(
      @PathVariable UUID applicationId, @Valid @ModelAttribute FileAppealForm form) {
    return ApiResponse.ok(
        OwnApplicationResponse.from(appeals.file(applicationId, form.reason(), form.contents())));
  }
}
