package vn.edu.hust.dmhust.modules.finance.contract;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A proposed housing change. {@code roomTypeIds} covers every room billed under the type. The
 * effective interval is a pair of instants (record 29 G-6), mapped by Finance to Vietnam business
 * months ({@code Asia/Ho_Chi_Minh}): every month the interval touches, even for one second, is
 * protected. An empty {@code effectiveToExclusive} is open-ended and protects every later billed
 * month.
 *
 * <p>{@code changeKind} names the caller's change for diagnostics, e.g. {@code RENT_RATE}, {@code
 * ROOM_TYPE} or {@code CAPACITY} (G-1 working assumption until housing confirms its list); it does
 * not narrow the check, since every generated line of the scope protects its month.
 */
public record ObligationChange(
    Set<UUID> roomIds,
    Set<UUID> roomTypeIds,
    Set<UUID> studentIds,
    Instant effectiveFrom,
    Optional<Instant> effectiveToExclusive,
    String changeKind) {
  /** Largest number of ids in each scope set. */
  public static final int MAX_IDS = 1000;

  public ObligationChange {
    roomIds = Set.copyOf(roomIds);
    roomTypeIds = Set.copyOf(roomTypeIds);
    studentIds = Set.copyOf(studentIds);
    Objects.requireNonNull(effectiveFrom);
    Objects.requireNonNull(effectiveToExclusive);
    Objects.requireNonNull(changeKind);
    if (changeKind.isBlank()) throw new IllegalArgumentException("Blank change kind");
    if (roomIds.isEmpty() && roomTypeIds.isEmpty() && studentIds.isEmpty())
      throw new IllegalArgumentException("An obligation change needs a room, room type or student");
    if (roomIds.size() > MAX_IDS || roomTypeIds.size() > MAX_IDS || studentIds.size() > MAX_IDS)
      throw new IllegalArgumentException("Obligation change scope is too large");
    if (effectiveToExclusive.isPresent() && !effectiveToExclusive.get().isAfter(effectiveFrom))
      throw new IllegalArgumentException("Empty obligation change interval");
  }
}
