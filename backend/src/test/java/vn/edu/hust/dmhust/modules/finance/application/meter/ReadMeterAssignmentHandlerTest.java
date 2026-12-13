package vn.edu.hust.dmhust.modules.finance.application.meter;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MeterAssignmentReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

class ReadMeterAssignmentHandlerTest {
  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-08")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void deniedActorCannotInspectAssignmentOrHistory() {
    var actors = mock(FinanceActorGuard.class);
    var repository = mock(MeterAssignmentReadRepository.class);
    var handler = new ReadMeterAssignmentHandler(actors, repository);
    when(actors.requireRead(Operation.FINANCE_METER_READ))
        .thenThrow(new AccessDeniedException("denied"));
    assertThatThrownBy(() -> handler.find(null)).isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(() -> handler.history(null, -1, 101))
        .isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(() -> handler.forMeter(null, -1, 101))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(repository);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-08")
  void invalidPageIsRejectedBeforeRepositoryAccess() {
    var repository = mock(MeterAssignmentReadRepository.class);
    var handler = new ReadMeterAssignmentHandler(mock(FinanceActorGuard.class), repository);
    var id = UUID.randomUUID();
    for (var bounds : List.of(new int[] {-1, 20}, new int[] {0, 0}, new int[] {0, 101})) {
      assertThatIllegalArgumentException()
          .isThrownBy(() -> handler.history(id, bounds[0], bounds[1]));
      assertThatIllegalArgumentException()
          .isThrownBy(() -> handler.forMeter(id, bounds[0], bounds[1]));
    }
    verifyNoInteractions(repository);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-08")
  void authorizedQueryPreservesAbsentAndEmptyPageSemantics() {
    var actors = mock(FinanceActorGuard.class);
    var repository = mock(MeterAssignmentReadRepository.class);
    var handler = new ReadMeterAssignmentHandler(actors, repository);
    var id = UUID.randomUUID();
    when(repository.find(id)).thenReturn(Optional.empty());
    when(repository.history(id, 1, 20)).thenReturn(Optional.empty());
    var page = new MeterAssignmentReadRepository.MeterPage(id, List.of(), 0, 0, 20);
    when(repository.forMeter(id, 0, 20)).thenReturn(Optional.of(page));
    assertThat(handler.find(id)).isEmpty();
    assertThat(handler.history(id, 1, 20)).isEmpty();
    assertThat(handler.forMeter(id, 0, 20)).contains(page);
    verify(actors, times(3)).requireRead(Operation.FINANCE_METER_READ);
  }
}
