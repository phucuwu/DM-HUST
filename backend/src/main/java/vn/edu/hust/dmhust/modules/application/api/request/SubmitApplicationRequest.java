package vn.edu.hust.dmhust.modules.application.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.application.application.ApplicationInput;

/** A new application (http-api.md, "Student DTOs (S3)", frozen 2026-12-19). */
@Schema(name = "SubmitApplicationRequest")
public record SubmitApplicationRequest(
    @NotNull UUID intakeId,
    @NotNull LocalDate stayStart,
    @NotNull LocalDate stayEnd,
    @Size(max = 500) String preferences,
    @NotNull Boolean claimsDisability,
    @NotNull Boolean claimsHardship,
    @NotNull Boolean declarationAccepted) {

  public ApplicationInput input() {
    return new ApplicationInput(stayStart, stayEnd, preferences, claimsDisability, claimsHardship);
  }
}
