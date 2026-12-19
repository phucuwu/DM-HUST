package vn.edu.hust.dmhust.modules.application.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A withdrawal with an optional reason (http-api.md, "Student DTOs (S3)"). */
@Schema(name = "WithdrawApplicationRequest")
public record WithdrawApplicationRequest(@NotNull Long revision, @Size(max = 500) String reason) {}
