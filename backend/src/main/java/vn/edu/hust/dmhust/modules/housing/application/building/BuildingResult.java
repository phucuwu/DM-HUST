package vn.edu.hust.dmhust.modules.housing.application.building;

import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.application.port.read.BuildingRow;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;

public record BuildingResult(
    UUID id, String code, String address, int floorCount, RecordStatus status, long version) {

  public static BuildingResult from(BuildingRow row) {
    return new BuildingResult(
        row.id(), row.code(), row.address(), row.floorCount(), row.status(), row.version());
  }
}
