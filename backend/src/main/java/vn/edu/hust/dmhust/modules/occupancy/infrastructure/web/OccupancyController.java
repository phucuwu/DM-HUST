package vn.edu.hust.dmhust.modules.occupancy.infrastructure.web;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.edu.hust.dmhust.modules.occupancy.application.ReadDashboard;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
@RequestMapping("/api/occupancy")
public class OccupancyController {
  private final ReadDashboard dashboard;

  public OccupancyController(ReadDashboard dashboard) {
    this.dashboard = dashboard;
  }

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
  public ResponseEntity<ApiResponse<ReadDashboard.Report>> snapshot(
      @RequestParam(required = false) String building,
      @RequestParam(required = false) String roomStatus) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(ApiResponse.ok(dashboard.read(building, roomStatus)));
  }
}
