package vn.edu.hust.dmhust.modules.application.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A student's appeal against a rejection (http-api.md, "Staff DTOs (S4)"). */
@Schema(name = "FileAppealRequest")
public record FileAppealRequest(@NotBlank @Size(max = 2000) String reason) {}
