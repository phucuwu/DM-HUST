package vn.edu.hust.dmhust.modules.housing.api.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import vn.edu.hust.dmhust.modules.housing.api.FieldNotEditable;

@Schema(name = "RoomTypeEditRequest")
public final class RoomTypeEditRequest extends PatchRequest {

  @NotNull private Long version;

  @Size(min = 1, max = 200)
  private String name;

  private String description;

  @FieldNotEditable(message = USE_TYPE_OPERATIONS)
  private Object bedCapacity;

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

  @JsonProperty("bedCapacity")
  void setBedCapacity(Object bedCapacity) {
    this.bedCapacity = forbidden(bedCapacity);
  }

  @JsonProperty("monthlyRent")
  void setMonthlyRent(Object monthlyRent) {
    this.monthlyRent = forbidden(monthlyRent);
  }

  public Long version() {
    return version;
  }

  public String name() {
    return name;
  }

  public boolean descriptionGiven() {
    return given("description");
  }

  public String description() {
    return description;
  }
}
