package vn.edu.hust.dmhust.modules.application.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A rejection with a reason (http-api.md, "Staff DTOs (S4)"). */
@Schema(name = "RejectRequest")
public record RejectRequest(@NotNull Long revision, @NotBlank @Size(max = 1000) String reason) {}
