package vn.edu.hust.dmhust.modules.housing.api;

import java.util.UUID;
import org.springframework.web.bind.annotation.*;
import vn.edu.hust.dmhust.modules.housing.api.response.HousingResponses.*;
import vn.edu.hust.dmhust.modules.housing.application.directory.query.ReadHousingDirectoryHandler;
import vn.edu.hust.dmhust.modules.housing.domain.*;
import vn.edu.hust.dmhust.platform.web.*;

@RestController
@RequestMapping("/api")
public class HousingDirectoryController {
  private final ReadHousingDirectoryHandler handler;

  public HousingDirectoryController(ReadHousingDirectoryHandler handler) {
    this.handler = handler;
  }

  @GetMapping("/buildings")
  public ApiResponse<PageResponse<BuildingView>> buildings(
      @RequestParam(required = false) RecordStatus status, @Sortable({"id"}) PageQuery page) {
    return ApiResponse.ok(
        PageResponse.of(handler.buildings(status, page.pageable()), BuildingView::from));
  }

  @GetMapping("/buildings/{buildingId}")
  public ApiResponse<BuildingView> building(@PathVariable UUID buildingId) {
    return ApiResponse.ok(BuildingView.from(handler.building(buildingId)));
  }

  @GetMapping("/room-types")
  public ApiResponse<PageResponse<RoomTypeView>> roomTypes(
      @RequestParam(required = false) RecordStatus status, @Sortable({"id"}) PageQuery page) {
    return ApiResponse.ok(
        PageResponse.of(handler.roomTypes(status, page.pageable()), RoomTypeView::from));
  }

  @GetMapping("/room-types/{roomTypeId}")
  public ApiResponse<RoomTypeView> roomType(@PathVariable UUID roomTypeId) {
    return ApiResponse.ok(RoomTypeView.from(handler.roomType(roomTypeId)));
  }

  @GetMapping("/rooms")
  public ApiResponse<PageResponse<RoomView>> rooms(
      @RequestParam(required = false) UUID buildingId,
      @RequestParam(required = false) String floor,
      @RequestParam(required = false) RoomStatus status,
      @Sortable({"id"}) PageQuery page) {
    return ApiResponse.ok(
        PageResponse.of(handler.rooms(buildingId, floor, status, page.pageable()), RoomView::from));
  }

  @GetMapping("/rooms/{roomId}")
  public ApiResponse<RoomView> room(@PathVariable UUID roomId) {
    return ApiResponse.ok(RoomView.from(handler.room(roomId)));
  }
}
