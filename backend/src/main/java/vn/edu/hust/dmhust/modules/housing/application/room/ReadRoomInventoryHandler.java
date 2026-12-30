package vn.edu.hust.dmhust.modules.housing.application.room;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomInventoryReadRepository;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery;

/** The housing half of contract C-18, with no permission check of its own. */
@Service
@Transactional(readOnly = true)
public class ReadRoomInventoryHandler implements RoomInventoryQuery {

  private final RoomInventoryReadRepository inventory;

  public ReadRoomInventoryHandler(RoomInventoryReadRepository inventory) {
    this.inventory = inventory;
  }

  @Override
  public List<InventoryRoom> rooms(Selection selection, String roomStatus, LocalDate day) {
    Objects.requireNonNull(day, "day");
    return selectsNothing(selection) ? List.of() : inventory.rooms(selection, roomStatus, day);
  }

  @Override
  public List<RoomRent> rents(Selection selection) {
    return selectsNothing(selection) ? List.of() : inventory.rents(selection);
  }

  @Override
  public List<RoomBeds> beds(Selection selection) {
    return selectsNothing(selection) ? List.of() : inventory.beds(selection);
  }

  private static boolean selectsNothing(Selection selection) {
    return selection.buildings().filter(Set::isEmpty).isPresent();
  }
}
