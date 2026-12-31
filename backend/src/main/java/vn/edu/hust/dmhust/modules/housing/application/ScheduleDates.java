package vn.edu.hust.dmhust.modules.housing.application;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.housing.contract.GeneratedObligationProbe.ChangeKind;
import vn.edu.hust.dmhust.modules.housing.contract.GeneratedObligationProbe.HousingChange;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * When a scheduled rent or room-type change takes effect: the first day of the next calendar month,
 * or of the month after the latest one already billed (BR-RT-06, BR-RT-32, BR-RM-45, BR-RM-55).
 */
@Component
public class ScheduleDates {

  /**
   * @param latestBilledMonth the billed month that moved the date; null when none did
   */
  public record NextDate(LocalDate effectiveFrom, YearMonth latestBilledMonth) {}

  private final HousingObligations obligations;
  private final BusinessCalendar calendar;

  public ScheduleDates(HousingObligations obligations, BusinessCalendar calendar) {
    this.obligations = obligations;
    this.calendar = calendar;
  }

  public LocalDate today() {
    return calendar.today();
  }

  /** The next date of a rent change of {@code roomTypeId}; in the caller's transaction. */
  // TRACE: US-S1-F04-009 AC-S1-F04-009-04 BR-RT-06 BR-RT-15 BR-RT-16 BR-RT-32
  public NextDate forRent(UUID roomTypeId) {
    return next(Set.of(), Set.of(roomTypeId), ChangeKind.RENT_RATE);
  }

  /** The next date of a type change of {@code roomId}; in the caller's transaction. */
  // TRACE: US-S1-F04-009 AC-S1-F04-009-05 BR-RM-44 BR-RM-45 BR-RM-55
  public NextDate forRoom(UUID roomId) {
    return next(Set.of(roomId), Set.of(), ChangeKind.ROOM_TYPE);
  }

  private NextDate next(Set<UUID> rooms, Set<UUID> types, ChangeKind kind) {
    LocalDate proposed = YearMonth.from(calendar.today()).plusMonths(1).atDay(1);
    Optional<YearMonth> billed =
        obligations.latestBilledMonth(
            new HousingChange(
                rooms,
                types,
                proposed.atStartOfDay(calendar.zone()).toInstant(),
                Optional.empty(),
                kind));
    return new NextDate(
        billed.map(month -> month.plusMonths(1).atDay(1)).orElse(proposed), billed.orElse(null));
  }
}
