package vn.edu.hust.dmhust.modules.housing.domain.repository.read;

import java.time.LocalDate;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;

/** The records the housing operations return (contracts/housing-api.md). Never entities. */
public final class DirectoryViews {

  private DirectoryViews() {}

  public record BuildingView(
      UUID id, String code, String address, int floorCount, RecordStatus status, long version) {}

  public record RoomTypeView(
      UUID id,
      String name,
      String description,
      RecordStatus status,
      int capacityVersion,
      int bedCapacity,
      Long monthlyRent,
      LocalDate rentEffectiveFrom,
      long version) {}

  public record RoomView(
      UUID id,
      UUID buildingId,
      String buildingCode,
      String floor,
      String roomNumber,
      RoomStatus status,
      UUID roomTypeId,
      String roomTypeName,
      int capacityVersion,
      int bedCapacity,
      Long monthlyRent,
      long version) {}
}
