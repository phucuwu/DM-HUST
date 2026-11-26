package vn.edu.hust.dmhust.modules.housing.application.room;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ReadSlice;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ReadWindow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomRow;
import vn.edu.hust.dmhust.modules.housing.domain.Floor;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

// TRACE: AC-S1-F05-002-01 BR-AUTH-04 BR-AUTH-49
@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ReadRoomHandler {

  private final RoomReadRepository repository;
  private final Permissions permissions;
  private final BusinessCalendar calendar;

  public ReadRoomHandler(
      RoomReadRepository repository, Permissions permissions, BusinessCalendar calendar) {
    this.repository = repository;
    this.permissions = permissions;
    this.calendar = calendar;
  }

  public Page<RoomResult> rooms(UUID buildingId, String floor, RoomStatus status, Pageable page) {
    permissions.require(Operation.BUILDING_ROOM_DIRECTORY_READ);
    if (floor != null) {
      floor = Floor.parse(floor).text();
    }
    ReadSlice<RoomRow> slice =
        repository.rooms(
            buildingId,
            floor,
            status == null ? null : status.name(),
            calendar.today(),
            window(page));
    return new PageImpl<>(slice.items().stream().map(this::visible).toList(), page, slice.total());
  }

  public RoomResult room(UUID id) {
    permissions.require(Operation.BUILDING_ROOM_DIRECTORY_READ);
    return visible(
        repository.room(id, calendar.today()).orElseThrow(HousingError.NOT_FOUND::exception));
  }

  private static ReadWindow window(Pageable p) {
    var order = p.getSort().getOrderFor("id");
    return new ReadWindow(p.getOffset(), p.getPageSize(), order != null && order.isDescending());
  }

  private RoomResult visible(RoomRow row) {
    RoomResult result = RoomResult.from(row);
    if (permissions.allows(Operation.CURRENT_RENT_READ)) {
      return result;
    }
    return new RoomResult(
        result.id(),
        result.buildingId(),
        result.buildingCode(),
        result.floor(),
        result.roomNumber(),
        result.status(),
        result.roomTypeId(),
        result.roomTypeName(),
        result.capacityVersion(),
        result.bedCapacity(),
        null,
        result.version());
  }
}
