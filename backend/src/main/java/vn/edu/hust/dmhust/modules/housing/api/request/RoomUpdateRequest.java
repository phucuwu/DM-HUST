package vn.edu.hust.dmhust.modules.housing.api.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.edu.hust.dmhust.modules.housing.api.FieldNotEditable;

@Schema(name = "RoomUpdateRequest")
public final class RoomUpdateRequest extends PatchRequest {

  @NotNull private Long version;

  @Size(min = 1, max = 20)
  private String roomNumber;

  @FieldNotEditable(message = ROOM_FIELD_FIXED)
  private Object buildingId;

  @FieldNotEditable(message = ROOM_FIELD_FIXED)
  private Object floor;

  @FieldNotEditable(message = ROOM_FIELD_FIXED)
  private Object roomTypeId;

  @FieldNotEditable(message = ROOM_FIELD_FIXED)
  private Object status;

  @FieldNotEditable(message = CAPACITY_AND_RENT_FROM_TYPE)
  private Object bedCapacity;

  @FieldNotEditable(message = CAPACITY_AND_RENT_FROM_TYPE)
  private Object capacity;

  @FieldNotEditable(message = CAPACITY_AND_RENT_FROM_TYPE)
  private Object monthlyRent;

  @FieldNotEditable(message = CAPACITY_AND_RENT_FROM_TYPE)
  private Object rent;

  @JsonProperty("version")
  void setVersion(Long version) {
    this.version = version;
  }

  @JsonProperty("roomNumber")
  void setRoomNumber(String roomNumber) {
    this.roomNumber = text("roomNumber", roomNumber);
  }

  @JsonProperty("buildingId")
  void setBuildingId(Object buildingId) {
    this.buildingId = forbidden(buildingId);
  }

  @JsonProperty("floor")
  void setFloor(Object floor) {
    this.floor = forbidden(floor);
  }

  @JsonProperty("roomTypeId")
  void setRoomTypeId(Object roomTypeId) {
    this.roomTypeId = forbidden(roomTypeId);
  }

  @JsonProperty("status")
  void setStatus(Object status) {
    this.status = forbidden(status);
  }

  @JsonProperty("bedCapacity")
  void setBedCapacity(Object bedCapacity) {
    this.bedCapacity = forbidden(bedCapacity);
  }

  @JsonProperty("capacity")
  void setCapacity(Object capacity) {
    this.capacity = forbidden(capacity);
  }

  @JsonProperty("monthlyRent")
  void setMonthlyRent(Object monthlyRent) {
    this.monthlyRent = forbidden(monthlyRent);
  }

  @JsonProperty("rent")
  void setRent(Object rent) {
    this.rent = forbidden(rent);
  }

  public Long version() {
    return version;
  }

  public String roomNumber() {
    return roomNumber;
  }
}
