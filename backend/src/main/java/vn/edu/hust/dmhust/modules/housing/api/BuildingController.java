package vn.edu.hust.dmhust.modules.housing.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.housing.api.response.HousingResponses.BuildingView;
import vn.edu.hust.dmhust.modules.housing.application.Outcome;
import vn.edu.hust.dmhust.modules.housing.application.building.command.ManageBuildingsHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

/** Building routes (contracts/housing-api.md §Buildings). Housing Manager only. */
@RestController
@RequestMapping("/api/buildings")
public class BuildingController {

  private final ManageBuildingsHandler buildings;

  public BuildingController(ManageBuildingsHandler buildings) {
    this.buildings = buildings;
  }

  @Operation(operationId = "createBuilding", summary = "Create a building (ACTIVE)")
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<BuildingView> create(@Valid @RequestBody HousingRequests.BuildingCreate body) {
    return ApiResponse.ok(
        BuildingView.from(
            buildings.create(
                body.code(), body.address(), PatchRequest.intValue(body.floorCount()))));
  }

  @Operation(operationId = "editBuilding", summary = "Edit code, address or floor count")
  @PatchMapping("/{buildingId}")
  public ApiResponse<BuildingView> edit(
      @PathVariable UUID buildingId, @Valid @RequestBody HousingRequests.BuildingEdit body) {
    body.rejectNulls("code", "address", "floorCount");
    return reply(
        buildings.edit(buildingId, body.version(), body.code(), body.address(), body.floorCount()),
        BuildingView::from);
  }

  @Operation(
      operationId = "deactivateBuilding",
      summary = "Deactivate; every room must be Inactive")
  @PostMapping("/{buildingId}/deactivate")
  public ApiResponse<BuildingView> deactivate(@PathVariable UUID buildingId) {
    return reply(buildings.deactivate(buildingId), BuildingView::from);
  }

  @Operation(operationId = "reactivateBuilding", summary = "Reactivate; rooms stay as they are")
  @PostMapping("/{buildingId}/reactivate")
  public ApiResponse<BuildingView> reactivate(@PathVariable UUID buildingId) {
    return reply(buildings.reactivate(buildingId), BuildingView::from);
  }

  @Operation(operationId = "deleteBuilding", summary = "Soft delete a building that has no room")
  @DeleteMapping("/{buildingId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public ResponseEntity<Void> delete(@PathVariable UUID buildingId) {
    buildings.delete(buildingId);
    return ResponseEntity.noContent().build();
  }

  static <T, R> ApiResponse<R> reply(
      Outcome<T> outcome, java.util.function.Function<T, R> response) {
    return ApiResponse.ok(response.apply(outcome.value()), outcome.message());
  }
}
