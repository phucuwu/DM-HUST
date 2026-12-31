package vn.edu.hust.dmhust.modules.housing.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.housing.application.ScheduleStatus;
import vn.edu.hust.dmhust.modules.housing.application.room.RoomTypeChangesResult;

@Schema(name = "RoomTypeChanges", description = "Every type of a room, by ascending date.")
public record RoomTypeChangesResponse(
    List<RoomTypeChange> entries,
    @Schema(nullable = true, description = "Null while a change is pending.")
        LocalDate nextEffectiveFrom,
    @Schema(nullable = true, description = "YYYY-MM, when a billed month moved the date.")
        String latestBilledMonth,
    @Schema(nullable = true, description = "The most beds reserved at one time from that date on.")
        Integer reservedBeds) {

  @Schema(name = "RoomTypeChange")
  public record RoomTypeChange(
      UUID roomTypeId,
      String roomTypeName,
      int capacityVersion,
      int bedCapacity,
      LocalDate effectiveFrom,
      ScheduleStatus status) {}

  public RoomTypeChangesResponse {
    entries = List.copyOf(entries);
  }

  public static RoomTypeChangesResponse from(RoomTypeChangesResult value) {
    return new RoomTypeChangesResponse(
        value.entries().stream()
            .map(e ->
                new RoomTypeChange(
                    e.type().roomTypeId(),
                    e.type().roomTypeName(),
                    e.type().capacityVersion(),
                    e.type().bedCapacity(),
                    e.type().effectiveFrom(),
                    e.status()))
            .toList(),
        value.nextEffectiveFrom(),
        value.latestBilledMonth() == null ? null : value.latestBilledMonth().toString(),
        value.reservedBeds());
  }
}
