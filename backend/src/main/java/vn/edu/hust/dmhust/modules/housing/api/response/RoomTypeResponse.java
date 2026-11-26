package vn.edu.hust.dmhust.modules.housing.api.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.application.roomtype.RoomTypeResult;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;

@Schema(
    name = "RoomType",
    description =
        "A room type with its latest capacity version and its rent effective today. Capacity and"
            + " rent change only through their own operations.")
public record RoomTypeResponse(
    UUID id,
    String name,
    String description,
    RecordStatus status,
    int capacityVersion,
    int bedCapacity,
    @JsonInclude(JsonInclude.Include.NON_NULL) Long monthlyRent,
    LocalDate rentEffectiveFrom,
    long version) {

  public static RoomTypeResponse from(RoomTypeResult value) {
    return new RoomTypeResponse(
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
