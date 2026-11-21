package vn.edu.hust.dmhust.modules.housing.infrastructure.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.domain.RoomStatus;

/**
 * Request bodies of the housing routes (contracts/housing-api.md). Text is trimmed before its
 * length is checked (data-model.md §2; analysis C1), so an overlong value is 400, never a database
 * error. Whole numbers are read as decimals and must have no fraction, so {@code 4.5} is refused
 * instead of being cut to 4. Any field not declared here is 400 {@code UNKNOWN_FIELD} (D-3).
 */
public final class HousingRequests {

  private HousingRequests() {}

  static final String CAPACITY_AND_RENT_FROM_TYPE =
      "Capacity and rent come from the room type; a room never stores them.";
  static final String USE_TYPE_OPERATIONS =
      "Capacity changes through POST /api/room-types/{roomTypeId}/capacity-versions; rent changes"
          + " through rent scheduling (Sprint 2).";
  static final String ROOM_FIELD_FIXED =
      "Cannot change: a room's building, floor, type and status change only through their own"
          + " operations.";

  private static String trim(String value) {
    return value == null ? null : value.strip();
  }

  // Buildings ------------------------------------------------------------------------------------

  @Schema(name = "BuildingCreateRequest")
  public record BuildingCreate(
      @NotBlank @Size(max = 20) String code,
      @NotBlank @Size(max = 500) String address,
      @NotNull @Positive @Digits(integer = 9, fraction = 0) BigDecimal floorCount) {

    public BuildingCreate {
      code = trim(code);
      address = trim(address);
    }
  }

  @Schema(name = "BuildingEditRequest")
  public static final class BuildingEdit extends PatchRequest {

    @NotNull private Long version;

    @Size(min = 1, max = 20)
    private String code;

    @Size(min = 1, max = 500)
    private String address;

    @Positive
    @Digits(integer = 9, fraction = 0)
    private BigDecimal floorCount;

    @JsonProperty("version")
    void setVersion(Long version) {
      this.version = version;
    }

    @JsonProperty("code")
    void setCode(String code) {
      this.code = text("code", code);
    }

    @JsonProperty("address")
    void setAddress(String address) {
      this.address = text("address", address);
    }

    @JsonProperty("floorCount")
    void setFloorCount(BigDecimal floorCount) {
      this.floorCount = number("floorCount", floorCount);
    }

    Long version() {
      return version;
    }

    String code() {
      return code;
    }

    String address() {
      return address;
    }

    Integer floorCount() {
      return intValue(floorCount);
    }
  }

  // Room types -----------------------------------------------------------------------------------

  @Schema(name = "RoomTypeCreateRequest")
  public record RoomTypeCreate(
      @NotBlank @Size(max = 200) String name,
      String description,
      @NotNull @Positive @Digits(integer = 9, fraction = 0) BigDecimal bedCapacity,
      @NotNull @Positive @Digits(integer = 18, fraction = 0) BigDecimal monthlyRent) {

    public RoomTypeCreate {
      name = trim(name);
    }
  }

  @Schema(name = "RoomTypeEditRequest")
  public static final class RoomTypeEdit extends PatchRequest {

    @NotNull private Long version;

    @Size(min = 1, max = 200)
    private String name;

    private String description;

    @JsonProperty
    @FieldNotEditable(message = USE_TYPE_OPERATIONS)
    private Object bedCapacity;

    @JsonProperty
    @FieldNotEditable(message = USE_TYPE_OPERATIONS)
    private Object monthlyRent;

    @JsonProperty("version")
    void setVersion(Long version) {
      this.version = version;
    }

    @JsonProperty("name")
    void setName(String name) {
      this.name = text("name", name);
    }

    @JsonProperty("description")
    void setDescription(String description) {
      this.description = text("description", description);
    }

    Long version() {
      return version;
    }

    String name() {
      return name;
    }

    boolean descriptionGiven() {
      return given("description");
    }

    String description() {
      return description;
    }
  }

  @Schema(name = "CapacityRevisionRequest")
  public record CapacityRevision(
      @NotNull @Positive @Digits(integer = 9, fraction = 0) BigDecimal bedCapacity) {}

  // Rooms ----------------------------------------------------------------------------------------

  @Schema(name = "RoomCreateRequest")
  public record RoomCreate(
      @NotNull UUID buildingId,
      @NotBlank @Size(max = 20) String floor,
      @NotBlank @Size(max = 20) String roomNumber,
      @NotNull UUID roomTypeId,
      @FieldNotEditable(message = CAPACITY_AND_RENT_FROM_TYPE) Object bedCapacity,
      @FieldNotEditable(message = CAPACITY_AND_RENT_FROM_TYPE) Object capacity,
      @FieldNotEditable(message = CAPACITY_AND_RENT_FROM_TYPE) Object monthlyRent,
      @FieldNotEditable(message = CAPACITY_AND_RENT_FROM_TYPE) Object rent) {

    public RoomCreate {
      floor = trim(floor);
      roomNumber = trim(roomNumber);
    }
  }

  @Schema(name = "RoomUpdateRequest")
  public static final class RoomUpdate extends PatchRequest {

    @NotNull private Long version;

    @Size(min = 1, max = 20)
    private String roomNumber;

    @JsonProperty
    @FieldNotEditable(message = ROOM_FIELD_FIXED)
    private Object buildingId;

    @JsonProperty
    @FieldNotEditable(message = ROOM_FIELD_FIXED)
    private Object floor;

    @JsonProperty
    @FieldNotEditable(message = ROOM_FIELD_FIXED)
    private Object roomTypeId;

    @JsonProperty
    @FieldNotEditable(message = ROOM_FIELD_FIXED)
    private Object status;

    @JsonProperty
    @FieldNotEditable(message = CAPACITY_AND_RENT_FROM_TYPE)
    private Object bedCapacity;

    @JsonProperty
    @FieldNotEditable(message = CAPACITY_AND_RENT_FROM_TYPE)
    private Object capacity;

    @JsonProperty
    @FieldNotEditable(message = CAPACITY_AND_RENT_FROM_TYPE)
    private Object monthlyRent;

    @JsonProperty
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

    Long version() {
      return version;
    }

    String roomNumber() {
      return roomNumber;
    }
  }

  @Schema(name = "RoomStatusRequest")
  public record RoomStatusChange(
      @NotNull
          @Schema(description = "AVAILABLE, UNDER_MAINTENANCE or INACTIVE; any other value is 400.")
          RoomStatus status) {}
}
