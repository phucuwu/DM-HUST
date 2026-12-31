package vn.edu.hust.dmhust.modules.housing.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

@Schema(name = "RoomTypeChangeRequest")
public record RoomTypeChangeRequest(
    @NotNull UUID roomTypeId,
    @Schema(description = "The nextEffectiveFrom that was shown.") @NotNull
        LocalDate effectiveFrom) {}
