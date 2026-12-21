package vn.edu.hust.dmhust.modules.application.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import vn.edu.hust.dmhust.modules.application.application.application.ApplicationInput;

/** An edit; the body replaces every editable field (http-api.md, "Student DTOs (S3)"). */
@Schema(name = "EditApplicationRequest")
public record EditApplicationRequest(
    @NotNull Long revision,
    @NotNull LocalDate stayStart,
    @NotNull LocalDate stayEnd,
    @Size(max = 500) String preferences,
    @NotNull Boolean claimsDisability,
    @NotNull Boolean claimsHardship) {

  public ApplicationInput input() {
    return new ApplicationInput(stayStart, stayEnd, preferences, claimsDisability, claimsHardship);
  }
}
