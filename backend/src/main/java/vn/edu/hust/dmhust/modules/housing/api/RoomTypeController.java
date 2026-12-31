package vn.edu.hust.dmhust.modules.housing.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.housing.api.request.CapacityRevisionRequest;
import vn.edu.hust.dmhust.modules.housing.api.request.PatchRequest;
import vn.edu.hust.dmhust.modules.housing.api.request.RoomTypeCreateRequest;
import vn.edu.hust.dmhust.modules.housing.api.request.RoomTypeEditRequest;
import vn.edu.hust.dmhust.modules.housing.api.response.RoomTypeResponse;
import vn.edu.hust.dmhust.modules.housing.application.Outcome;
import vn.edu.hust.dmhust.modules.housing.application.roomtype.ManageRoomTypeHandler;
import vn.edu.hust.dmhust.modules.housing.application.roomtype.ReadRoomTypeHandler;
import vn.edu.hust.dmhust.modules.housing.application.roomtype.RoomTypeResult;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;
import vn.edu.hust.dmhust.platform.web.Sortable;

/**
 * Room-type routes (contracts/housing-api.md §Room types). There is no DELETE route (BR-RT-27).
 * Rent changes are in {@link ScheduledChangeController}.
 */
@RestController
@RequestMapping("/api/room-types")
public class RoomTypeController {

  private final ManageRoomTypeHandler types;
  private final ReadRoomTypeHandler readTypes;

  // TRACE: US-S1-F04-005 AC-S1-F04-005-05 BR-RT-27
  public RoomTypeController(ManageRoomTypeHandler types, ReadRoomTypeHandler readTypes) {
    this.types = types;
    this.readTypes = readTypes;
  }

  @Operation(
      operationId = "roomTypes",
      tags = {"housing-directory-controller"})
  @GetMapping
  public ApiResponse<PageResponse<RoomTypeResponse>> roomTypes(
      @RequestParam(required = false) RecordStatus status, @Sortable({"id"}) PageQuery page) {
    return ApiResponse.ok(
        PageResponse.of(readTypes.roomTypes(status, page.pageable()), RoomTypeResponse::from));
  }

  @Operation(
      operationId = "roomType",
      tags = {"housing-directory-controller"})
  @GetMapping("/{roomTypeId}")
  public ApiResponse<RoomTypeResponse> roomType(@PathVariable UUID roomTypeId) {
    return ApiResponse.ok(RoomTypeResponse.from(readTypes.roomType(roomTypeId)));
  }

  @Operation(operationId = "createRoomType", summary = "Create a type, capacity version 1, rent")
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<RoomTypeResponse> create(@Valid @RequestBody RoomTypeCreateRequest body) {
    return ApiResponse.ok(
        RoomTypeResponse.from(
            types.create(
                body.name(),
                body.description(),
                PatchRequest.intValue(body.bedCapacity()),
                body.monthlyRent().longValueExact())));
  }

  @Operation(operationId = "editRoomType", summary = "Edit the name or description only")
  @PatchMapping("/{roomTypeId}")
  public ApiResponse<RoomTypeResponse> edit(
      @PathVariable UUID roomTypeId, @Valid @RequestBody RoomTypeEditRequest body) {
    body.rejectNulls("name");
    return BuildingController.reply(
        types.edit(
            roomTypeId, body.version(), body.name(), body.descriptionGiven(), body.description()),
        RoomTypeResponse::from);
  }

  @Operation(operationId = "reviseRoomTypeCapacity", summary = "Add the next capacity version")
  @PostMapping("/{roomTypeId}/capacity-versions")
  public ResponseEntity<ApiResponse<RoomTypeResponse>> reviseCapacity(
      @PathVariable UUID roomTypeId, @Valid @RequestBody CapacityRevisionRequest body) {
    Outcome<RoomTypeResult> outcome =
        types.reviseCapacity(roomTypeId, PatchRequest.intValue(body.bedCapacity()));
    return ResponseEntity.status(outcome.changed() ? HttpStatus.CREATED : HttpStatus.OK)
        .body(BuildingController.reply(outcome, RoomTypeResponse::from));
  }

  @Operation(operationId = "deactivateRoomType", summary = "Deactivate; existing rooms keep it")
  @PostMapping("/{roomTypeId}/deactivate")
  public ApiResponse<RoomTypeResponse> deactivate(@PathVariable UUID roomTypeId) {
    return BuildingController.reply(types.deactivate(roomTypeId), RoomTypeResponse::from);
  }

  @Operation(operationId = "reactivateRoomType", summary = "Reactivate")
  @PostMapping("/{roomTypeId}/reactivate")
  public ApiResponse<RoomTypeResponse> reactivate(@PathVariable UUID roomTypeId) {
    return BuildingController.reply(types.reactivate(roomTypeId), RoomTypeResponse::from);
  }
}
