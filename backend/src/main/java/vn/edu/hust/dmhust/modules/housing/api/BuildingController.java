package vn.edu.hust.dmhust.modules.housing.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.housing.api.request.BuildingCreateRequest;
import vn.edu.hust.dmhust.modules.housing.api.request.BuildingEditRequest;
import vn.edu.hust.dmhust.modules.housing.api.request.PatchRequest;
import vn.edu.hust.dmhust.modules.housing.api.response.BuildingResponse;
import vn.edu.hust.dmhust.modules.housing.application.Outcome;
import vn.edu.hust.dmhust.modules.housing.application.building.ManageBuildingHandler;
import vn.edu.hust.dmhust.modules.housing.application.building.ReadBuildingHandler;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;
import vn.edu.hust.dmhust.platform.web.Sortable;

/** Building routes (contracts/housing-api.md §Buildings). */
@RestController
@RequestMapping("/api/buildings")
public class BuildingController {

  private final ManageBuildingHandler buildings;
  private final ReadBuildingHandler readBuildings;

  public BuildingController(ManageBuildingHandler buildings, ReadBuildingHandler readBuildings) {
    this.buildings = buildings;
    this.readBuildings = readBuildings;
  }

  @Operation(
      operationId = "buildings",
      tags = {"housing-directory-controller"})
  @GetMapping
  public ApiResponse<PageResponse<BuildingResponse>> buildings(
      @RequestParam(required = false) RecordStatus status, @Sortable({"id"}) PageQuery page) {
    return ApiResponse.ok(
        PageResponse.of(readBuildings.buildings(status, page.pageable()), BuildingResponse::from));
  }

  @Operation(
      operationId = "building",
      tags = {"housing-directory-controller"})
  @GetMapping("/{buildingId}")
  public ApiResponse<BuildingResponse> building(@PathVariable UUID buildingId) {
    return ApiResponse.ok(BuildingResponse.from(readBuildings.building(buildingId)));
  }

  @Operation(operationId = "createBuilding", summary = "Create a building (ACTIVE)")
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ApiResponse<BuildingResponse> create(@Valid @RequestBody BuildingCreateRequest body) {
    return ApiResponse.ok(
        BuildingResponse.from(
            buildings.create(
                body.code(), body.address(), PatchRequest.intValue(body.floorCount()))));
  }

  @Operation(operationId = "editBuilding", summary = "Edit code, address or floor count")
  @PatchMapping("/{buildingId}")
  public ApiResponse<BuildingResponse> edit(
      @PathVariable UUID buildingId, @Valid @RequestBody BuildingEditRequest body) {
    body.rejectNulls("code", "address", "floorCount");
    return reply(
        buildings.edit(buildingId, body.version(), body.code(), body.address(), body.floorCount()),
        BuildingResponse::from);
  }

  @Operation(
      operationId = "deactivateBuilding",
      summary = "Deactivate; every room must be Inactive")
  @PostMapping("/{buildingId}/deactivate")
  public ApiResponse<BuildingResponse> deactivate(@PathVariable UUID buildingId) {
    return reply(buildings.deactivate(buildingId), BuildingResponse::from);
  }

  @Operation(operationId = "reactivateBuilding", summary = "Reactivate; rooms stay as they are")
  @PostMapping("/{buildingId}/reactivate")
  public ApiResponse<BuildingResponse> reactivate(@PathVariable UUID buildingId) {
    return reply(buildings.reactivate(buildingId), BuildingResponse::from);
  }

  @Operation(operationId = "deleteBuilding", summary = "Soft delete a building that has no room")
  @DeleteMapping("/{buildingId}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public ResponseEntity<Void> delete(@PathVariable UUID buildingId) {
    buildings.delete(buildingId);
    return ResponseEntity.noContent().build();
  }

  static <T, R> ApiResponse<R> reply(Outcome<T> outcome, Function<T, R> response) {
    return ApiResponse.ok(response.apply(outcome.value()), outcome.message());
  }
}
