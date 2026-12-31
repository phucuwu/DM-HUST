package vn.edu.hust.dmhust.modules.housing.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import vn.edu.hust.dmhust.modules.housing.application.ScheduleStatus;
import vn.edu.hust.dmhust.modules.housing.application.roomtype.RentChangesResult;

@Schema(name = "RentChanges", description = "Every rent of a room type, by ascending date.")
public record RentChangesResponse(
    List<RentChange> entries,
    @Schema(nullable = true, description = "Null while a change is pending.")
        LocalDate nextEffectiveFrom,
    @Schema(nullable = true, description = "YYYY-MM, when a billed month moved the date.")
        String latestBilledMonth) {

  @Schema(name = "RentChange")
  public record RentChange(long monthlyRent, LocalDate effectiveFrom, ScheduleStatus status) {}

  public RentChangesResponse {
    entries = List.copyOf(entries);
  }

  public static RentChangesResponse from(RentChangesResult value) {
    return new RentChangesResponse(
        value.entries().stream()
            .map(e -> new RentChange(e.monthlyRent(), e.effectiveFrom(), e.status()))
            .toList(),
        value.nextEffectiveFrom(),
        value.latestBilledMonth() == null ? null : value.latestBilledMonth().toString());
  }
}
