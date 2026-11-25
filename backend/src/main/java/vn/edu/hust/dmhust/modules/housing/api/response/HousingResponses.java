package vn.edu.hust.dmhust.modules.housing.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;

/** The records the housing operations return (contracts/housing-api.md). Never entities. */
public final class HousingResponses {

  private HousingResponses() {}

  @Schema(name = "Building", description = "A dormitory building.")
  public record BuildingView(
      UUID id, String code, String address, int floorCount, RecordStatus status, long version) {
    public static BuildingView from(
        vn.edu.hust.dmhust.modules.housing.application.HousingViews.BuildingView value) {
      return new BuildingView(
          value.id(),
          value.code(),
          value.address(),
          value.floorCount(),
          value.status(),
          value.version());
    }

    public static BuildingView from(
        vn.edu.hust.dmhust.modules.housing.application.port.read.DirectoryViews.BuildingView
            value) {
      return new BuildingView(
          value.id(),
          value.code(),
          value.address(),
          value.floorCount(),
          value.status(),
          value.version());
    }
  }

  @Schema(
      name = "RoomType",
      description =
          "A room type with its latest capacity version and its rent effective today. Capacity and"
              + " rent change only through their own operations.")
  public record RoomTypeView(
      UUID id,
      String name,
      String description,
      RecordStatus status,
      int capacityVersion,
      int bedCapacity,
      @com.fasterxml.jackson.annotation.JsonInclude(
              com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
          Long monthlyRent,
      LocalDate rentEffectiveFrom,
      long version) {
    public static RoomTypeView from(
        vn.edu.hust.dmhust.modules.housing.application.HousingViews.RoomTypeView value) {
      return new RoomTypeView(
          value.id(),
          value.name(),
          value.description(),
          value.status(),
          value.capacityVersion(),
          value.bedCapacity(),
          value.monthlyRent(),
          value.rentEffectiveFrom(),
          value.version());
    }

    public static RoomTypeView from(
        vn.edu.hust.dmhust.modules.housing.application.port.read.DirectoryViews.RoomTypeView
            value) {
      return new RoomTypeView(
          value.id(),
          value.name(),
          value.description(),
          value.status(),
          value.capacityVersion(),
          value.bedCapacity(),
          value.monthlyRent(),
          value.rentEffectiveFrom(),
          value.version());
    }
  }

  @Schema(
      name = "Room",
      description =
          "A room. bedCapacity and monthlyRent are derived from its current room type; a room"
              + " stores neither (BR-RM-39).")
  public record RoomView(
      UUID id,
      UUID buildingId,
      String buildingCode,
      String floor,
      String roomNumber,
      RoomStatus status,
      UUID roomTypeId,
      String roomTypeName,
      Integer capacityVersion,
      Integer bedCapacity,
      @com.fasterxml.jackson.annotation.JsonInclude(
              com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
          Long monthlyRent,
      long version) {
    public static RoomView from(
        vn.edu.hust.dmhust.modules.housing.application.HousingViews.RoomView value) {
      return new RoomView(
          value.id(),
          value.buildingId(),
          value.buildingCode(),
          value.floor(),
          value.roomNumber(),
          value.status(),
          value.roomTypeId(),
          value.roomTypeName(),
          value.capacityVersion(),
          value.bedCapacity(),
          value.monthlyRent(),
          value.version());
    }

    public static RoomView from(
        vn.edu.hust.dmhust.modules.housing.application.port.read.DirectoryViews.RoomView value) {
      return new RoomView(
          value.id(),
          value.buildingId(),
          value.buildingCode(),
          value.floor(),
          value.roomNumber(),
          value.status(),
          value.roomTypeId(),
          value.roomTypeName(),
          value.capacityVersion(),
          value.bedCapacity(),
          value.monthlyRent(),
          value.version());
    }
  }
}
