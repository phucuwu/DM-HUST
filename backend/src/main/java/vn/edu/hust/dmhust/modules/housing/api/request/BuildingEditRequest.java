package vn.edu.hust.dmhust.modules.housing.api.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

@Schema(name = "BuildingEditRequest")
public final class BuildingEditRequest extends PatchRequest {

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

  public Long version() {
    return version;
  }

  public String code() {
    return code;
  }

  public String address() {
    return address;
  }

  public Integer floorCount() {
    return intValue(floorCount);
  }
}
