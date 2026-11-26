package vn.edu.hust.dmhust.modules.occupancy.api;

import static vn.edu.hust.dmhust.modules.identity.contract.Operation.ROOM_CAPACITY_HISTORY_READ;
import static vn.edu.hust.dmhust.modules.identity.contract.Operation.ROOM_RENT_HISTORY_READ;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.occupancy.api.response.CapacityEntryResponse;
import vn.edu.hust.dmhust.modules.occupancy.api.response.OccupancyReportResponse;
import vn.edu.hust.dmhust.modules.occupancy.api.response.RentEntryResponse;
import vn.edu.hust.dmhust.modules.occupancy.api.response.RoomHistoryResponse;
import vn.edu.hust.dmhust.modules.occupancy.application.DashboardAccess;
import vn.edu.hust.dmhust.modules.occupancy.application.occupancy.ReadOccupancyHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
@RequestMapping("/api/occupancy")
public class OccupancyController {
  private final ReadOccupancyHandler occupancy;
  private final DashboardAccess access;

  public OccupancyController(ReadOccupancyHandler occupancy, DashboardAccess access) {
    this.occupancy = occupancy;
    this.access = access;
  }

  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "400",
      description = "Invalid roomStatus")
  @GetMapping
  @Operation(
      operationId = "readOccupancy",
      summary = "Read occupancy for the current staff member's buildings")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "200",
      description = "Scoped snapshot or source unavailable")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "401",
      description = "Sign-in required")
  @io.swagger.v3.oas.annotations.responses.ApiResponse(
      responseCode = "403",
      description = "Dashboard operation required")
  public ResponseEntity<ApiResponse<OccupancyReportResponse>> snapshot(
      @RequestParam(required = false) String building,
      @RequestParam(required = false) String roomStatus) {
    access.current();
    String validBuilding = OccupancyQueryValidator.validateBuilding(building);
    String validRoomStatus = OccupancyQueryValidator.validateRoomStatus(roomStatus);
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(
            ApiResponse.ok(
                OccupancyReportResponse.from(occupancy.read(validBuilding, validRoomStatus))));
  }

  @GetMapping("/rent-history")
  @Operation(
      operationId = "readRoomRentHistory",
      tags = {"room-history-controller"})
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
        .body(ApiResponse.ok(RoomHistoryResponse.fromRents(occupancy.rents(validBuilding))));
  }

  @GetMapping("/capacity-history")
  @Operation(
      operationId = "readRoomCapacityHistory",
      tags = {"room-history-controller"})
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
        .body(
            ApiResponse.ok(
                RoomHistoryResponse.fromCapacities(occupancy.capacities(validBuilding))));
  }
}
