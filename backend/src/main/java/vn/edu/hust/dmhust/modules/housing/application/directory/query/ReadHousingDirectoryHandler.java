package vn.edu.hust.dmhust.modules.housing.application.directory.query;

import java.util.UUID;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import vn.edu.hust.dmhust.modules.housing.domain.*;
import vn.edu.hust.dmhust.modules.housing.domain.repository.read.*;
import vn.edu.hust.dmhust.modules.housing.domain.repository.read.DirectoryViews.*;
import vn.edu.hust.dmhust.modules.identity.contract.*;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

// TRACE: AC-S1-F05-002-01 BR-AUTH-04 BR-AUTH-49
@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ReadHousingDirectoryHandler {
  private final HousingDirectoryRepository repository;
  private final Permissions permissions;
  private final BusinessCalendar calendar;

  public ReadHousingDirectoryHandler(
      HousingDirectoryRepository repository, Permissions permissions, BusinessCalendar calendar) {
    this.repository = repository;
    this.permissions = permissions;
    this.calendar = calendar;
  }

  public Page<BuildingView> buildings(RecordStatus status, Pageable page) {
    permissions.require(Operation.BUILDING_ROOM_DIRECTORY_READ);
    return page(repository.buildings(status == null ? null : status.name(), window(page)), page);
  }

  public BuildingView building(UUID id) {
    permissions.require(Operation.BUILDING_ROOM_DIRECTORY_READ);
    return repository
        .building(id)
        .orElseThrow(() -> new HousingRuleException(HousingError.NOT_FOUND));
  }

  public Page<RoomTypeView> roomTypes(RecordStatus status, Pageable page) {
    permissions.require(Operation.ROOM_TYPE_DETAILS_READ);
    return page(
            repository.roomTypes(
                status == null ? null : status.name(), calendar.today(), window(page)),
            page)
        .map(this::visible);
  }

  public RoomTypeView roomType(UUID id) {
    permissions.require(Operation.ROOM_TYPE_DETAILS_READ);
    return visible(
        repository
            .roomType(id, calendar.today())
            .orElseThrow(() -> new HousingRuleException(HousingError.NOT_FOUND)));
  }

  public Page<RoomView> rooms(UUID buildingId, String floor, RoomStatus status, Pageable page) {
    permissions.require(Operation.BUILDING_ROOM_DIRECTORY_READ);
    if (floor != null) floor = Floor.parse(floor).text();
    return page(
            repository.rooms(
                buildingId,
                floor,
                status == null ? null : status.name(),
                calendar.today(),
                window(page)),
            page)
        .map(this::visible);
  }

  public RoomView room(UUID id) {
    permissions.require(Operation.BUILDING_ROOM_DIRECTORY_READ);
    return visible(
        repository
            .room(id, calendar.today())
            .orElseThrow(() -> new HousingRuleException(HousingError.NOT_FOUND)));
  }

  private HousingDirectoryRepository.Window window(Pageable p) {
    var order = p.getSort().getOrderFor("id");
    return new HousingDirectoryRepository.Window(
        p.getOffset(), p.getPageSize(), order != null && order.isDescending());
  }

  private <T> Page<T> page(HousingDirectoryRepository.Slice<T> result, Pageable p) {
    return new PageImpl<>(result.items(), p, result.total());
  }

  private RoomTypeView visible(RoomTypeView v) {
    if (permissions.allows(Operation.CURRENT_RENT_READ)) return v;
    return new RoomTypeView(
        v.id(),
        v.name(),
        v.description(),
        v.status(),
        v.capacityVersion(),
        v.bedCapacity(),
        null,
        null,
        v.version());
  }

  private RoomView visible(RoomView v) {
    if (permissions.allows(Operation.CURRENT_RENT_READ)) return v;
    return new RoomView(
        v.id(),
        v.buildingId(),
        v.buildingCode(),
        v.floor(),
        v.roomNumber(),
        v.status(),
        v.roomTypeId(),
        v.roomTypeName(),
        v.capacityVersion(),
        v.bedCapacity(),
        null,
        v.version());
  }
}
