package vn.edu.hust.dmhust.modules.housing.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.housing.api.response.HousingResponses.RoomView;
import vn.edu.hust.dmhust.modules.housing.application.room.command.ManageRoomsHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/**
 * Room routes (contracts/housing-api.md §Rooms). Housing Manager only. There is no DELETE route:
 * rooms are never deleted (BR-RM-13).
 */
@RestController
@RequestMapping("/api/rooms")
public class RoomController {

  private final ManageRoomsHandler rooms;

  // TRACE: US-S1-F04-008 AC-S1-F04-008-07 BR-RM-13 BR-RM-15
  public RoomController(ManageRoomsHandler rooms) {
    this.rooms = rooms;
  }

  // TRACE: US-S1-F04-006 AC-S1-F04-006-04 BR-RM-39 BR-RM-47 BR-RT-09 BR-RT-11
  // TRACE: US-S1-F04-006 AC-S1-F04-006-08 BR-RM-39 BR-RT-09 BR-RT-11
  @Operation(
      operationId = "createRoom",
      summary = "Create a room; capacity and rent come from its type")
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<RoomView> create(@Valid @RequestBody HousingRequests.RoomCreate body) {
    return ApiResponse.ok(
        RoomView.from(
            rooms.create(body.buildingId(), body.floor(), body.roomNumber(), body.roomTypeId())));
  }

  @Operation(operationId = "updateRoom", summary = "Change the room number only")
  @PatchMapping("/{roomId}")
  public ApiResponse<RoomView> update(
      @PathVariable UUID roomId, @Valid @RequestBody HousingRequests.RoomUpdate body) {
    body.rejectNulls("roomNumber");
    return BuildingController.reply(
        rooms.update(roomId, body.version(), body.roomNumber()), RoomView::from);
  }

  // TRACE: US-S1-F04-008 AC-S1-F04-008-06 BR-RM-23
  // TRACE: US-S1-F04-008 AC-S1-F04-008-09
  @Operation(operationId = "changeRoomStatus", summary = "Change the operational status")
  @PostMapping("/{roomId}/status")
  public ApiResponse<RoomView> changeStatus(
      @PathVariable UUID roomId, @Valid @RequestBody HousingRequests.RoomStatusChange body) {
    return BuildingController.reply(rooms.changeStatus(roomId, body.status()), RoomView::from);
  }
}
