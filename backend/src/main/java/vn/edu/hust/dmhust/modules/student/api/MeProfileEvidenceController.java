package vn.edu.hust.dmhust.modules.student.api;

import io.swagger.v3.oas.annotations.Operation;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.edu.hust.dmhust.modules.student.api.response.EvidenceFileResponse;
import vn.edu.hust.dmhust.modules.student.application.authorization.RequireStudent;
import vn.edu.hust.dmhust.modules.student.application.evidence.ManageProfileEvidenceHandler;
import vn.edu.hust.dmhust.modules.student.application.evidence.ReadProfileEvidenceHandler;
import vn.edu.hust.dmhust.modules.student.contract.ProfileEvidence.EvidenceContent;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/** The signed-in student's own supporting files (S2-F12 slice S9; contracts/http-api.md N-12). */
@RestController
@RequireStudent
@RequestMapping("/api/me/profile/evidence-files")
public class MeProfileEvidenceController {

  private final ManageProfileEvidenceHandler manage;
  private final ReadProfileEvidenceHandler read;

  public MeProfileEvidenceController(
      ManageProfileEvidenceHandler manage, ReadProfileEvidenceHandler read) {
    this.manage = manage;
    this.read = read;
  }

  /** Operation {@code listOwnEvidenceFiles}. */
  @Operation(
      operationId = "listOwnEvidenceFiles",
      tags = {"student-evidence-controller"})
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Current files by slot, or every version with history=true")
  // TRACE: US-S2-F12-010 AC-S2-F12-010-01
  @GetMapping
  public ApiResponse<List<EvidenceFileResponse>> list(
      @RequestParam(defaultValue = "false") boolean history) {
    return ApiResponse.ok(read.own(history).stream().map(EvidenceFileResponse::from).toList());
  }

  /** Operation {@code addOwnEvidenceFile}. */
  @Operation(
      operationId = "addOwnEvidenceFile",
      tags = {"student-evidence-controller"})
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "201",
      description = "Stored as the slot's current version; an earlier one is kept, superseded")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "No profile submitted yet")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "409",
      description = "EVIDENCE_QUOTA_EXCEEDED")
  // TRACE: US-S2-F12-010 AC-S2-F12-010-01
  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<ApiResponse<EvidenceFileResponse>> add(
      @RequestParam(name = "slot", required = false) String slot,
      @RequestPart(name = "file", required = false) MultipartFile file) {
    byte[] content;
    try {
      content = file == null ? null : file.getBytes();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ApiResponse.ok(EvidenceFileResponse.from(manage.upload(slot, content))));
  }

  /** Operation {@code removeOwnEvidenceFile}. */
  @Operation(
      operationId = "removeOwnEvidenceFile",
      tags = {"student-evidence-controller"})
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "204",
      description = "The slot's current version is removed; it stays in the history")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "VALIDATION_FAILED")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "The slot has no current file")
  // TRACE: US-S2-F12-010 AC-S2-F12-010-01 BR-AUTH-68
  // A POST action, not DELETE: nothing is deleted, the version is only marked removed, and no
  // route under /api/me has a DELETE form (BR-AUTH-68; NoDeleteOperationIT).
  @PostMapping("/{slot}/remove")
  public ResponseEntity<Void> remove(@PathVariable String slot) {
    manage.withdraw(slot);
    return ResponseEntity.noContent().build();
  }

  /** Operation {@code getOwnEvidenceFileContent}. */
  @Operation(
      operationId = "getOwnEvidenceFileContent",
      tags = {"student-evidence-controller"})
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "The version's bytes, as an attachment")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "404",
      description = "NOT_FOUND, also for another student's file")
  // TRACE: US-S2-F12-010 AC-S2-F12-010-03
  @GetMapping("/{fileId}/content")
  public ResponseEntity<byte[]> content(@PathVariable UUID fileId) {
    EvidenceContent found = read.ownContent(fileId);
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(found.contentType()))
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            ContentDisposition.attachment().filename("evidence-" + fileId).build().toString())
        .header("X-Content-Type-Options", "nosniff")
        .cacheControl(CacheControl.noStore())
        .body(found.content());
  }
}
