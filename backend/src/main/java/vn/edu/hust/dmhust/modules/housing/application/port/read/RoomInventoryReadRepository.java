package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.time.LocalDate;
import java.util.List;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery.InventoryRoom;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery.RoomBeds;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery.RoomRent;
import vn.edu.hust.dmhust.modules.housing.contract.RoomInventoryQuery.Selection;

/** The queries behind {@code RoomInventoryQuery}; a set of buildings in it is never empty. */
public interface RoomInventoryReadRepository {

  List<InventoryRoom> rooms(Selection selection, String roomStatus, LocalDate day);

  List<RoomRent> rents(Selection selection);

  List<RoomBeds> beds(Selection selection);
}
