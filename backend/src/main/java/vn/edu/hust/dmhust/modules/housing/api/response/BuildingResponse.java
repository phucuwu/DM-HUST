package vn.edu.hust.dmhust.modules.housing.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.application.building.BuildingResult;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;

@Schema(name = "Building", description = "A dormitory building.")
public record BuildingResponse(
    UUID id, String code, String address, int floorCount, RecordStatus status, long version) {

  public static BuildingResponse from(BuildingResult value) {
    return new BuildingResponse(
        value.id(),
        value.code(),
        value.address(),
        value.floorCount(),
        value.status(),
        value.version());
  }
}
