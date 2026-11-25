package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/** Read-only query port and projections for the housing module. */
public interface HousingReadRepository {

  /** A room's current type, capacity and rent (ERD v1 §8). */
  record RoomTypeAt(
      UUID roomTypeId,
      String roomTypeName,
      int capacityVersion,
      int bedCapacity,
      Long monthlyRent) {}

  /** A type's latest capacity and its current rent. */
  record TypeFigures(
      int capacityVersion, int bedCapacity, Long monthlyRent, LocalDate rentEffectiveFrom) {}

  long highestUsedFloor(UUID buildingId);

  boolean buildingHasNonInactiveRoom(UUID buildingId);

  boolean buildingHasAnyRoom(UUID buildingId);

  boolean buildingCodeTaken(String code, UUID exceptId);

  boolean roomTypeNameTaken(String name, UUID exceptId);

  boolean roomNumberTaken(UUID buildingId, String number, UUID exceptId);

  boolean typeReferenced(UUID roomTypeId, LocalDate today);

  boolean pendingIncoming(UUID roomTypeId, LocalDate today);

  Optional<RoomTypeAt> roomTypeAt(UUID roomId, LocalDate today);

  Optional<TypeFigures> typeFigures(UUID roomTypeId, LocalDate today);

  Optional<String> buildingCode(UUID buildingId);
}
