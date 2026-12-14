package vn.edu.hust.dmhust.modules.finance.application.meter;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

class ManageMeterAssignmentResourceHandlerTest {
  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-002-01")
  @Tag("BR-AUTH-03")
  void deniedAssignmentNeverReadsTheBody() {
    var actors = mock(FinanceActorGuard.class);
    var manager = mock(PlatformTransactionManager.class);
    var command = mock(ManageMeterAssignmentHandler.class);
    when(actors.requirePreflight(Operation.FINANCE_METER_MANAGE))
        .thenThrow(new AccessDeniedException("Denied"));
    var handler = new ManageMeterAssignmentResourceHandler(manager, actors, command);
    assertThatThrownBy(() ->
            handler.assignStream(
                () -> {
                  throw new AssertionError("Body opened");
                },
                body -> {
                  throw new AssertionError("Parsed");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(manager, command);
  }

  @Test
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-002-01")
  @Tag("BR-AUTH-04")
  void revokedActorRollsBackBeforeParsingOrAssigning() {
    var actors = mock(FinanceActorGuard.class);
    var manager = mock(PlatformTransactionManager.class);
    var command = mock(ManageMeterAssignmentHandler.class);
    when(actors.requirePreflight(Operation.FINANCE_METER_MANAGE)).thenReturn(UUID.randomUUID());
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(actors.requireMutation(Operation.FINANCE_METER_MANAGE))
        .thenThrow(new AccessDeniedException("Revoked"));
    var handler = new ManageMeterAssignmentResourceHandler(manager, actors, command);
    assertThatThrownBy(() ->
            handler.assignStream(
                () -> new ByteArrayInputStream(new byte[] {123, 125}),
                body -> {
                  throw new AssertionError("Parsed after revocation");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verify(manager).rollback(any());
    verifyNoInteractions(command);
  }
}
