package vn.edu.hust.dmhust.modules.occupancy.api;

import static vn.edu.hust.dmhust.modules.identity.contract.Operation.*;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.edu.hust.dmhust.modules.occupancy.api.RoomHistoryResponse.CapacityEntryResponse;
import vn.edu.hust.dmhust.modules.occupancy.api.RoomHistoryResponse.RentEntryResponse;
import vn.edu.hust.dmhust.modules.occupancy.application.DashboardAccess;
import vn.edu.hust.dmhust.modules.occupancy.application.history.query.ReadRoomHistoryHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
@RequestMapping("/api/occupancy")
public class RoomHistoryController {
  private final ReadRoomHistoryHandler read;
  private final DashboardAccess access;

  public RoomHistoryController(ReadRoomHistoryHandler read, DashboardAccess access) {
    this.read = read;
    this.access = access;
  }

  @GetMapping("/rent-history")
  @Operation(operationId = "readRoomRentHistory")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Scoped history")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "401",
      description = "Sign-in required")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "Room history grant required")
  public ResponseEntity<ApiResponse<RoomHistoryResponse<RentEntryResponse>>> rents(
      @RequestParam(required = false) String building) {
    access.current(ROOM_RENT_HISTORY_READ);
    String validBuilding = OccupancyQueryValidator.validateBuilding(building);
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(ApiResponse.ok(RoomHistoryResponse.fromRents(read.rents(validBuilding))));
  }

  @GetMapping("/capacity-history")
  @Operation(operationId = "readRoomCapacityHistory")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Scoped history")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "401",
      description = "Sign-in required")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "Room history grant required")
  public ResponseEntity<ApiResponse<RoomHistoryResponse<CapacityEntryResponse>>> capacities(
      @RequestParam(required = false) String building) {
    access.current(ROOM_CAPACITY_HISTORY_READ);
    String validBuilding = OccupancyQueryValidator.validateBuilding(building);
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(ApiResponse.ok(RoomHistoryResponse.fromCapacities(read.capacities(validBuilding))));
  }
}
