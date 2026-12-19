package vn.edu.hust.dmhust.modules.finance.application.metering;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReadingDirectoryReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

class ReadReadingDirectoryHandlerTest {
  private final FinanceActorGuard actors = mock(FinanceActorGuard.class);
  private final ReadingDirectoryReadRepository readings =
      mock(ReadingDirectoryReadRepository.class);
  private final ReadReadingDirectoryHandler handler =
      new ReadReadingDirectoryHandler(actors, readings);

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-002-08")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void bothReadsDenyBeforeParsingScopeOrQueryingStorage() {
    when(actors.requireRead(Operation.FINANCE_READING_READ))
        .thenThrow(new AccessDeniedException("Denied"));
    assertThatThrownBy(() ->
            handler.page(() -> {
              throw new AssertionError("Must not parse query");
            }))
        .isInstanceOf(AccessDeniedException.class);
    assertThatThrownBy(() ->
            handler.history(() -> {
              throw new AssertionError("Must not parse scope");
            }))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(readings);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void allowedQueriesPreserveRepositoryPagesAndMissingOwnersWithoutInventingData() {
    when(actors.requireRead(Operation.FINANCE_READING_READ)).thenReturn(UUID.randomUUID());
    var q = new ReadingDirectoryReadRepository.Query(null, null, null, 0, 20, "observedAt,desc");
    var page = new ReadingDirectoryReadRepository.Page(null, List.of(), 0, 0, 20);
    when(readings.page(q)).thenReturn(page);
    assertThat(handler.page(() -> q)).isSameAs(page);
    var id = UUID.randomUUID();
    when(readings.history(id, 0, 20)).thenReturn(Optional.empty());
    assertThat(handler.history(() -> new ReadReadingDirectoryHandler.HistoryQuery(id, 0, 20)))
        .isEmpty();
  }
}
