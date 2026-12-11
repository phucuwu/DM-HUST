package vn.edu.hust.dmhust.modules.application.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

/** The {@code version} the caller saw, for publish and cancel. */
@Schema(name = "IntakeVersionRequest")
public record IntakeVersionRequest(@NotNull Long version) {}
