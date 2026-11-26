package vn.edu.hust.dmhust.modules.housing.api.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.api.FieldNotEditable;

@Schema(name = "RoomCreateRequest")
public record RoomCreateRequest(
    @NotNull UUID buildingId,
    @NotBlank @Size(max = 20) String floor,
    @NotBlank @Size(max = 20) String roomNumber,
    @NotNull UUID roomTypeId,
    @JsonProperty @FieldNotEditable(message = PatchRequest.CAPACITY_AND_RENT_FROM_TYPE)
        Object bedCapacity,
    @JsonProperty @FieldNotEditable(message = PatchRequest.CAPACITY_AND_RENT_FROM_TYPE)
        Object capacity,
    @JsonProperty @FieldNotEditable(message = PatchRequest.CAPACITY_AND_RENT_FROM_TYPE)
        Object monthlyRent,
    @JsonProperty @FieldNotEditable(message = PatchRequest.CAPACITY_AND_RENT_FROM_TYPE)
        Object rent) {

  public RoomCreateRequest {
    floor = PatchRequest.trim(floor);
    roomNumber = PatchRequest.trim(roomNumber);
  }
}
