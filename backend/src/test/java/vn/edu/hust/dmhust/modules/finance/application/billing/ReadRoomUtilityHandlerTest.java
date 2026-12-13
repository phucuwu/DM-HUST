package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.RoomUtilitySourceReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;

class ReadRoomUtilityHandlerTest {
  private static final YearMonth MONTH = YearMonth.of(2024, 2);
  private static final Instant END = Instant.parse("2024-02-29T17:00:00Z");

  @Test
  @Tag("AC-S2-F15-002-05")
  @Tag("AC-S2-F15-005-02")
  void unfinishedMonthDoesNotReadOrEstimateAnySources() {
    var sources = mock(RoomUtilitySourceReadRepository.class);
    var handler =
        new ReadRoomUtilityHandler(Clock.fixed(END.minusNanos(1), ZoneOffset.UTC), sources);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> handler.read(UUID.randomUUID(), Meter.Utility.WATER, MONTH));
    verifyNoInteractions(sources);
  }

  @Test
  @Tag("AC-S2-F15-002-05")
  @Tag("AC-S2-F15-005-02")
  void mismatchedRoomUtilityMonthOrReferenceCannotAuthorizeCalculation() {
    var sources = mock(RoomUtilitySourceReadRepository.class);
    var handler = new ReadRoomUtilityHandler(Clock.fixed(END, ZoneOffset.UTC), sources);
    var room = UUID.randomUUID();
    for (var wrong :
        List.of(
            new RoomUtilitySourceReadRepository.Snapshot(
                UUID.randomUUID(), Meter.Utility.WATER, MONTH, END, List.of(), Map.of()),
            new RoomUtilitySourceReadRepository.Snapshot(
                room, Meter.Utility.ELECTRICITY, MONTH, END, List.of(), Map.of()),
            new RoomUtilitySourceReadRepository.Snapshot(
                room, Meter.Utility.WATER, MONTH.minusMonths(1), END, List.of(), Map.of()),
            new RoomUtilitySourceReadRepository.Snapshot(
                room, Meter.Utility.WATER, MONTH, END.minusSeconds(1), List.of(), Map.of()))) {
      when(sources.read(room, Meter.Utility.WATER, MONTH, END)).thenReturn(wrong);
      assertThatIllegalStateException()
          .isThrownBy(() -> handler.read(room, Meter.Utility.WATER, MONTH));
    }
  }
}
