package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;

public record BuildingRow(
    UUID id, String code, String address, int floorCount, RecordStatus status, long version) {}
