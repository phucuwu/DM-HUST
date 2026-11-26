package vn.edu.hust.dmhust.modules.housing.application.roomtype;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ReadSlice;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ReadWindow;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeReadRepository;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeRow;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.modules.identity.contract.Permissions;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

// TRACE: AC-S1-F05-002-01 BR-AUTH-04 BR-AUTH-49
@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class ReadRoomTypeHandler {

  private final RoomTypeReadRepository repository;
  private final Permissions permissions;
  private final BusinessCalendar calendar;

  public ReadRoomTypeHandler(
      RoomTypeReadRepository repository, Permissions permissions, BusinessCalendar calendar) {
    this.repository = repository;
    this.permissions = permissions;
    this.calendar = calendar;
  }

  public Page<RoomTypeResult> roomTypes(RecordStatus status, Pageable page) {
    permissions.require(Operation.ROOM_TYPE_DETAILS_READ);
    ReadSlice<RoomTypeRow> slice =
        repository.roomTypes(status == null ? null : status.name(), calendar.today(), window(page));
    return new PageImpl<>(slice.items().stream().map(this::visible).toList(), page, slice.total());
  }

  public RoomTypeResult roomType(UUID id) {
    permissions.require(Operation.ROOM_TYPE_DETAILS_READ);
    return visible(
        repository.roomType(id, calendar.today()).orElseThrow(HousingError.NOT_FOUND::exception));
  }

  private static ReadWindow window(Pageable p) {
    var order = p.getSort().getOrderFor("id");
    return new ReadWindow(p.getOffset(), p.getPageSize(), order != null && order.isDescending());
  }

  private RoomTypeResult visible(RoomTypeRow row) {
    RoomTypeResult result = RoomTypeResult.from(row);
    if (permissions.allows(Operation.CURRENT_RENT_READ)) {
      return result;
    }
    return new RoomTypeResult(
        result.id(),
        result.name(),
        result.description(),
        result.status(),
        result.capacityVersion(),
        result.bedCapacity(),
        null,
        null,
        result.version());
  }
}
