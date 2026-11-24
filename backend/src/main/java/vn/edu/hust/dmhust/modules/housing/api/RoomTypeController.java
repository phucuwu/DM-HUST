package vn.edu.hust.dmhust.modules.housing.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.housing.api.response.HousingResponses.RoomTypeView;
import vn.edu.hust.dmhust.modules.housing.application.Outcome;
import vn.edu.hust.dmhust.modules.housing.application.roomtype.command.ManageRoomTypesHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/**
 * Room-type routes (contracts/housing-api.md §Room types). Housing Manager only. There is no DELETE
 * route (BR-RT-27) and no rent route (PR-RT-01 is Sprint 2).
 */
@RestController
@RequestMapping("/api/room-types")
public class RoomTypeController {

  private final ManageRoomTypesHandler types;

  // TRACE: US-S1-F04-005 AC-S1-F04-005-05 BR-RT-27
  public RoomTypeController(ManageRoomTypesHandler types) {
    this.types = types;
  }

  @Operation(operationId = "createRoomType", summary = "Create a type, capacity version 1, rent")
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<RoomTypeView> create(@Valid @RequestBody HousingRequests.RoomTypeCreate body) {
    return ApiResponse.ok(
        RoomTypeView.from(
            types.create(
                body.name(),
                body.description(),
                PatchRequest.intValue(body.bedCapacity()),
                body.monthlyRent().longValueExact())));
  }

  @Operation(operationId = "editRoomType", summary = "Edit the name or description only")
  @PatchMapping("/{roomTypeId}")
  public ApiResponse<RoomTypeView> edit(
      @PathVariable UUID roomTypeId, @Valid @RequestBody HousingRequests.RoomTypeEdit body) {
    body.rejectNulls("name");
    return BuildingController.reply(
        types.edit(
            roomTypeId, body.version(), body.name(), body.descriptionGiven(), body.description()),
        RoomTypeView::from);
  }

  @Operation(operationId = "reviseRoomTypeCapacity", summary = "Add the next capacity version")
  @PostMapping("/{roomTypeId}/capacity-versions")
  public ResponseEntity<ApiResponse<RoomTypeView>> reviseCapacity(
      @PathVariable UUID roomTypeId, @Valid @RequestBody HousingRequests.CapacityRevision body) {
    Outcome<vn.edu.hust.dmhust.modules.housing.application.HousingViews.RoomTypeView> outcome =
        types.reviseCapacity(roomTypeId, PatchRequest.intValue(body.bedCapacity()));
    return ResponseEntity.status(outcome.changed() ? HttpStatus.CREATED : HttpStatus.OK)
        .body(BuildingController.reply(outcome, RoomTypeView::from));
  }

  @Operation(operationId = "deactivateRoomType", summary = "Deactivate; existing rooms keep it")
  @PostMapping("/{roomTypeId}/deactivate")
  public ApiResponse<RoomTypeView> deactivate(@PathVariable UUID roomTypeId) {
    return BuildingController.reply(types.deactivate(roomTypeId), RoomTypeView::from);
  }

  @Operation(operationId = "reactivateRoomType", summary = "Reactivate")
  @PostMapping("/{roomTypeId}/reactivate")
  public ApiResponse<RoomTypeView> reactivate(@PathVariable UUID roomTypeId) {
    return BuildingController.reply(types.reactivate(roomTypeId), RoomTypeView::from);
  }
}
