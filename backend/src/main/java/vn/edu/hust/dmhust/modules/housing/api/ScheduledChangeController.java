package vn.edu.hust.dmhust.modules.housing.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.housing.api.request.RentChangeRequest;
import vn.edu.hust.dmhust.modules.housing.api.request.RoomTypeChangeRequest;
import vn.edu.hust.dmhust.modules.housing.api.response.RentChangesResponse;
import vn.edu.hust.dmhust.modules.housing.api.response.RoomTypeChangesResponse;
import vn.edu.hust.dmhust.modules.housing.application.Outcome;
import vn.edu.hust.dmhust.modules.housing.application.room.ManageRoomTypeChangeHandler;
import vn.edu.hust.dmhust.modules.housing.application.room.ReadRoomTypeChangeHandler;
import vn.edu.hust.dmhust.modules.housing.application.roomtype.ManageRentChangeHandler;
import vn.edu.hust.dmhust.modules.housing.application.roomtype.ReadRentChangeHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/**
 * Scheduled rent and room-type changes (contracts/scheduled-changes.md). A scheduled change is
 * final: there is no route to edit, replace or cancel it (BR-RT-17, BR-RM-54).
 */
@RestController
public class ScheduledChangeController {

  private final ReadRentChangeHandler readRents;
  private final ManageRentChangeHandler rents;
  private final ReadRoomTypeChangeHandler readTypes;
  private final ManageRoomTypeChangeHandler types;

  public ScheduledChangeController(
      ReadRentChangeHandler readRents,
      ManageRentChangeHandler rents,
      ReadRoomTypeChangeHandler readTypes,
      ManageRoomTypeChangeHandler types) {
    this.readRents = readRents;
    this.rents = rents;
    this.readTypes = readTypes;
    this.types = types;
  }

  @Operation(operationId = "rentChanges", summary = "Rents of a type and the next possible date")
  @GetMapping("/api/room-types/{roomTypeId}/rent-changes")
  public ApiResponse<RentChangesResponse> rentChanges(@PathVariable UUID roomTypeId) {
    return ApiResponse.ok(RentChangesResponse.from(readRents.read(roomTypeId)));
  }

  @Operation(operationId = "scheduleRentChange", summary = "Schedule one final rent change")
  @PostMapping("/api/room-types/{roomTypeId}/rent-changes")
  public ResponseEntity<ApiResponse<RentChangesResponse>> scheduleRentChange(
      @PathVariable UUID roomTypeId, @Valid @RequestBody RentChangeRequest body) {
    boolean changed =
        rents.schedule(roomTypeId, body.monthlyRent().longValueExact(), body.effectiveFrom());
    return reply(changed, RentChangesResponse.from(readRents.read(roomTypeId)));
  }

  @Operation(
      operationId = "roomTypeChanges",
      summary = "Types of a room and the next possible date")
  @GetMapping("/api/rooms/{roomId}/type-changes")
  public ApiResponse<RoomTypeChangesResponse> roomTypeChanges(@PathVariable UUID roomId) {
    return ApiResponse.ok(RoomTypeChangesResponse.from(readTypes.read(roomId)));
  }

  @Operation(operationId = "scheduleRoomTypeChange", summary = "Schedule one final type change")
  @PostMapping("/api/rooms/{roomId}/type-changes")
  public ResponseEntity<ApiResponse<RoomTypeChangesResponse>> scheduleRoomTypeChange(
      @PathVariable UUID roomId, @Valid @RequestBody RoomTypeChangeRequest body) {
    boolean changed = types.schedule(roomId, body.roomTypeId(), body.effectiveFrom());
    return reply(changed, RoomTypeChangesResponse.from(readTypes.read(roomId)));
  }

  private static <T> ResponseEntity<ApiResponse<T>> reply(boolean changed, T body) {
    return ResponseEntity.status(changed ? HttpStatus.CREATED : HttpStatus.OK)
        .body(ApiResponse.ok(body, changed ? null : Outcome.NO_CHANGE));
  }
}
