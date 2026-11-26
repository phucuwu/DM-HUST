package vn.edu.hust.dmhust.modules.housing.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;

@Schema(name = "RoomStatusRequest")
public record RoomStatusRequest(
    @NotNull
        @Schema(description = "AVAILABLE, UNDER_MAINTENANCE or INACTIVE; any other value is 400.")
        RoomStatus status) {}
