package vn.edu.hust.dmhust.modules.occupancy.api;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import vn.edu.hust.dmhust.modules.occupancy.application.dashboard.query.ReadDashboardHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;

@RestController
@RequestMapping("/api/occupancy")
public class OccupancyController {
  private final ReadDashboardHandler dashboard;

  public OccupancyController(ReadDashboardHandler dashboard) {
    this.dashboard = dashboard;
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
  public ResponseEntity<ApiResponse<ReadDashboardHandler.Report>> snapshot(
      @RequestParam(required = false) String building,
      @RequestParam(required = false) String roomStatus) {
    if (roomStatus != null
        && !java.util.Set.of("Available", "UnderMaintenance", "Inactive").contains(roomStatus)) {
      throw new vn.edu.hust.dmhust.platform.web.InvalidRequestException(
          java.util.List.of(
              new vn.edu.hust.dmhust.platform.web.ApiError.FieldError(
                  "roomStatus", "NOT_ALLOWED", "Use Available, UnderMaintenance or Inactive.")));
    }
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(ApiResponse.ok(dashboard.read(building, roomStatus)));
  }
}
