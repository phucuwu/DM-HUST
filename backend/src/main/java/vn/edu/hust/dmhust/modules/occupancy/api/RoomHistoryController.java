package vn.edu.hust.dmhust.modules.occupancy.api;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.edu.hust.dmhust.modules.occupancy.application.history.query.ReadRoomHistoryHandler;
import vn.edu.hust.dmhust.modules.occupancy.domain.repository.read.RoomHistorySource;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
@RequestMapping("/api/occupancy")
public class RoomHistoryController {
  private final ReadRoomHistoryHandler read;

  public RoomHistoryController(ReadRoomHistoryHandler read) {
    this.read = read;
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
  public ResponseEntity<ApiResponse<ReadRoomHistoryHandler.History<RoomHistorySource.Rent>>> rents(
      @RequestParam(required = false) String building) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(ApiResponse.ok(read.rents(building)));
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
  public ResponseEntity<ApiResponse<ReadRoomHistoryHandler.History<RoomHistorySource.Capacity>>>
      capacities(@RequestParam(required = false) String building) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(ApiResponse.ok(read.capacities(building)));
  }
}
