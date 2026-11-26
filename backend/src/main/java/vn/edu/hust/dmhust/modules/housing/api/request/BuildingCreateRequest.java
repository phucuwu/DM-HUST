package vn.edu.hust.dmhust.modules.housing.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

@Schema(name = "BuildingCreateRequest")
public record BuildingCreateRequest(
    @NotBlank @Size(max = 20) String code,
    @NotBlank @Size(max = 500) String address,
    @NotNull @Positive @Digits(integer = 9, fraction = 0) BigDecimal floorCount) {

  public BuildingCreateRequest {
    code = PatchRequest.trim(code);
    address = PatchRequest.trim(address);
  }
}
