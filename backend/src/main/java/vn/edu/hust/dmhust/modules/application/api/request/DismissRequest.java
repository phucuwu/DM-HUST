package vn.edu.hust.dmhust.modules.application.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Dismissing an appeal with a note (http-api.md, "Staff DTOs (S4)"). */
@Schema(name = "DismissRequest")
public record DismissRequest(@NotBlank @Size(max = 1000) String decisionNote) {}
