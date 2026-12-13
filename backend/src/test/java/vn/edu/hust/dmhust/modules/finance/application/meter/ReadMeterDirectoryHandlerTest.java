package vn.edu.hust.dmhust.modules.finance.application.meter;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MeterReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

class ReadMeterDirectoryHandlerTest {
  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-002-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void authorizationPrecedesValidationAndDirectoryDisclosure() {
    var actors = mock(FinanceActorGuard.class);
    var meters = mock(MeterReadRepository.class);
    var handler = new ReadMeterDirectoryHandler(actors, meters);
    when(actors.requireRead(Operation.FINANCE_METER_READ))
        .thenThrow(new AccessDeniedException("denied"));
    assertThatThrownBy(() -> handler.read(-1, 101, null, "invalid"))
        .isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(() -> handler.find(null)).isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(meters);
    doReturn(UUID.randomUUID()).when(actors).requireRead(Operation.FINANCE_METER_READ);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> handler.read(0, 20, null, "id;DROP TABLE"));
    verifyNoInteractions(meters);
    var expected = new MeterReadRepository.Page(List.of(), 0, 0, 20);
    when(meters.list(0, 20, Optional.of(Meter.Utility.WATER), true)).thenReturn(expected);
    assertThat(handler.read(0, 20, Meter.Utility.WATER, "id,desc")).isEqualTo(expected);
    var missing = UUID.randomUUID();
    when(meters.find(missing)).thenReturn(Optional.empty());
    assertThat(handler.find(missing)).isEmpty();
  }
}
