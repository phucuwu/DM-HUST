package vn.edu.hust.dmhust.modules.housing.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

@Schema(name = "RoomTypeCreateRequest")
public record RoomTypeCreateRequest(
    @NotBlank @Size(max = 200) String name,
    String description,
    @NotNull @Positive @Digits(integer = 9, fraction = 0) BigDecimal bedCapacity,
    @NotNull @Positive @Digits(integer = 18, fraction = 0) BigDecimal monthlyRent) {

  public RoomTypeCreateRequest {
    name = PatchRequest.trim(name);
  }
}
