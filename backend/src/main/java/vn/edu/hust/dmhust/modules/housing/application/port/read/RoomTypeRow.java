package vn.edu.hust.dmhust.modules.housing.application.port.read;

import java.time.LocalDate;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.domain.RecordStatus;

public record RoomTypeRow(
    UUID id,
    String name,
    String description,
    RecordStatus status,
    int capacityVersion,
    int bedCapacity,
    Long monthlyRent,
    LocalDate rentEffectiveFrom,
    long version) {}
