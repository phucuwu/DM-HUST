package vn.edu.hust.dmhust.modules.housing.application.roomtype;

import java.time.LocalDate;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.application.port.read.RoomTypeRow;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;

public record RoomTypeResult(
    UUID id,
    String name,
    String description,
    RecordStatus status,
    int capacityVersion,
    int bedCapacity,
    Long monthlyRent,
    LocalDate rentEffectiveFrom,
    long version) {

  public static RoomTypeResult from(RoomTypeRow row) {
    return new RoomTypeResult(
        row.id(),
        row.name(),
        row.description(),
        row.status(),
        row.capacityVersion(),
        row.bedCapacity(),
        row.monthlyRent(),
        row.rentEffectiveFrom(),
        row.version());
  }
}
