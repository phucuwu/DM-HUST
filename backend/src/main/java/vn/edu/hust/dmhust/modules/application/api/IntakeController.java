package vn.edu.hust.dmhust.modules.application.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.application.api.request.IntakeDraftRequest;
import vn.edu.hust.dmhust.modules.application.api.request.IntakeEditRequest;
import vn.edu.hust.dmhust.modules.application.api.request.IntakeVersionRequest;
import vn.edu.hust.dmhust.modules.application.api.response.IntakeResponse;
import vn.edu.hust.dmhust.modules.application.application.intake.IntakeOutcome;
import vn.edu.hust.dmhust.modules.application.application.intake.ManageIntakeHandler;
import vn.edu.hust.dmhust.modules.application.application.intake.ReadIntakeHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;

/** Staff intake routes (specs/013-s2-applications/contracts/http-api.md, staff). */
@RestController
@RequestMapping("/api/intakes")
public class IntakeController {

  private final ManageIntakeHandler intakes;
  private final ReadIntakeHandler readIntakes;

  public IntakeController(ManageIntakeHandler intakes, ReadIntakeHandler readIntakes) {
    this.intakes = intakes;
    this.readIntakes = readIntakes;
  }

  @Operation(operationId = "intakes", summary = "List intakes, newest first")
  @GetMapping
  public ApiResponse<PageResponse<IntakeResponse>> intakes(
      @RequestParam(required = false) Boolean published, PageQuery page) {
    return ApiResponse.ok(
        PageResponse.of(readIntakes.intakes(published, page.pageable()), IntakeResponse::from));
  }

  @Operation(operationId = "intake", summary = "Read one intake")
  @GetMapping("/{intakeId}")
  public ApiResponse<IntakeResponse> intake(@PathVariable UUID intakeId) {
    return ApiResponse.ok(IntakeResponse.from(readIntakes.intake(intakeId)));
  }

  @Operation(operationId = "createIntake", summary = "Create an intake draft")
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<IntakeResponse> create(@Valid @RequestBody IntakeDraftRequest body) {
    return ApiResponse.ok(IntakeResponse.from(intakes.create(body.input())));
  }

  @Operation(operationId = "editIntake", summary = "Replace the draft of an unpublished intake")
  @PatchMapping("/{intakeId}")
  public ApiResponse<IntakeResponse> edit(
      @PathVariable UUID intakeId, @Valid @RequestBody IntakeEditRequest body) {
    return reply(intakes.edit(intakeId, body.version(), body.input()));
  }

  @Operation(operationId = "publishIntake", summary = "Publish a complete intake")
  @PostMapping("/{intakeId}/publish")
  public ApiResponse<IntakeResponse> publish(
      @PathVariable UUID intakeId, @Valid @RequestBody IntakeVersionRequest body) {
    return ApiResponse.ok(IntakeResponse.from(intakes.publish(intakeId, body.version())));
  }

  @Operation(operationId = "cancelIntake", summary = "Cancel a published intake before it opens")
  @PostMapping("/{intakeId}/cancel")
  public ApiResponse<IntakeResponse> cancel(
      @PathVariable UUID intakeId, @Valid @RequestBody IntakeVersionRequest body) {
    return reply(intakes.cancel(intakeId, body.version()));
  }

  private static ApiResponse<IntakeResponse> reply(IntakeOutcome outcome) {
    return ApiResponse.ok(IntakeResponse.from(outcome.value()), outcome.message());
  }
}
