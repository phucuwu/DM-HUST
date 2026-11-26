package vn.edu.hust.dmhust.modules.housing.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.housing.api.request.RoomCreateRequest;
import vn.edu.hust.dmhust.modules.housing.api.request.RoomStatusRequest;
import vn.edu.hust.dmhust.modules.housing.api.request.RoomUpdateRequest;
import vn.edu.hust.dmhust.modules.housing.api.response.RoomResponse;
import vn.edu.hust.dmhust.modules.housing.application.room.ManageRoomHandler;
import vn.edu.hust.dmhust.modules.housing.application.room.ReadRoomHandler;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;
import vn.edu.hust.dmhust.platform.web.Sortable;

/**
 * Room routes (contracts/housing-api.md §Rooms). There is no DELETE route: rooms are never deleted
 * (BR-RM-13).
 */
@RestController
@RequestMapping("/api/rooms")
public class RoomController {

  private final ManageRoomHandler rooms;
  private final ReadRoomHandler readRooms;

  // TRACE: US-S1-F04-008 AC-S1-F04-008-07 BR-RM-13 BR-RM-15
  public RoomController(ManageRoomHandler rooms, ReadRoomHandler readRooms) {
    this.rooms = rooms;
    this.readRooms = readRooms;
  }

  @Operation(
      operationId = "rooms",
      tags = {"housing-directory-controller"})
  @GetMapping
  public ApiResponse<PageResponse<RoomResponse>> rooms(
      @RequestParam(required = false) UUID buildingId,
      @RequestParam(required = false) String floor,
      @RequestParam(required = false) RoomStatus status,
      @Sortable({"id"}) PageQuery page) {
    return ApiResponse.ok(
        PageResponse.of(
            readRooms.rooms(buildingId, floor, status, page.pageable()), RoomResponse::from));
  }

  @Operation(
      operationId = "room",
      tags = {"housing-directory-controller"})
  @GetMapping("/{roomId}")
  public ApiResponse<RoomResponse> room(@PathVariable UUID roomId) {
    return ApiResponse.ok(RoomResponse.from(readRooms.room(roomId)));
  }

  // TRACE: US-S1-F04-006 AC-S1-F04-006-04 BR-RM-39 BR-RM-47 BR-RT-09 BR-RT-11
  // TRACE: US-S1-F04-006 AC-S1-F04-006-08 BR-RM-39 BR-RT-09 BR-RT-11
  @Operation(
      operationId = "createRoom",
      summary = "Create a room; capacity and rent come from its type")
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<RoomResponse> create(@Valid @RequestBody RoomCreateRequest body) {
    return ApiResponse.ok(
        RoomResponse.from(
            rooms.create(body.buildingId(), body.floor(), body.roomNumber(), body.roomTypeId())));
  }

  @Operation(operationId = "updateRoom", summary = "Change the room number only")
  @PatchMapping("/{roomId}")
  public ApiResponse<RoomResponse> update(
      @PathVariable UUID roomId, @Valid @RequestBody RoomUpdateRequest body) {
    body.rejectNulls("roomNumber");
    return BuildingController.reply(
        rooms.update(roomId, body.version(), body.roomNumber()), RoomResponse::from);
  }

  // TRACE: US-S1-F04-008 AC-S1-F04-008-06 BR-RM-23
  // TRACE: US-S1-F04-008 AC-S1-F04-008-09
  @Operation(operationId = "changeRoomStatus", summary = "Change the operational status")
  @PostMapping("/{roomId}/status")
  public ApiResponse<RoomResponse> changeStatus(
      @PathVariable UUID roomId, @Valid @RequestBody RoomStatusRequest body) {
    return BuildingController.reply(rooms.changeStatus(roomId, body.status()), RoomResponse::from);
  }
}
