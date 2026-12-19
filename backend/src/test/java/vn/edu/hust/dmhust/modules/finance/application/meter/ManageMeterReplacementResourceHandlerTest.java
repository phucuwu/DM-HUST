package vn.edu.hust.dmhust.modules.finance.application.meter;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.DomainException;

class ManageMeterReplacementResourceHandlerTest {
  @Test
  @Tag("AC-S2-F15-002-06")
  void repositorySourceRejectionsAre409ButUnknownTranslatedFailuresStayInternal() {
    var guard = mock(FinanceActorGuard.class);
    var manager = mock(PlatformTransactionManager.class);
    var command = mock(ManageMeterReplacementHandler.class);
    var actor = UUID.randomUUID();
    when(guard.requirePreflight(Operation.FINANCE_METER_MANAGE)).thenReturn(actor);
    when(guard.requireMutation(Operation.FINANCE_METER_MANAGE)).thenReturn(actor);
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    var facade = new ManageMeterReplacementResourceHandler(manager, guard, command);
    var input =
        new ManageMeterReplacementResourceHandler.Replace(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID().toString(),
            UUID.randomUUID(),
            java.time.Instant.parse("2027-01-15T00:00:00Z"),
            UUID.randomUUID(),
            "Replacement");
    var message = "Stale assignment, unsupported boundary or replacement evidence";
    for (RuntimeException failure :
        java.util.List.of(
            new IllegalArgumentException(message),
            new org.springframework.dao.InvalidDataAccessApiUsageException(
                "translated", new IllegalArgumentException(message)))) {
      doThrow(failure)
          .when(command)
          .replace(any(), any(), any(), any(), any(), any(), any(), any());
      assertThatThrownBy(() ->
              facade.replaceStream(
                  () -> new java.io.ByteArrayInputStream(new byte[] {123, 125}), text -> input))
          .isInstanceOfSatisfying(
              DomainException.class,
              error -> assertThat(error.code()).isEqualTo("METER_SOURCE_CONFLICT"));
    }
    var unknown =
        new org.springframework.dao.InvalidDataAccessApiUsageException(
            "unknown", new IllegalArgumentException("private repository failure"));
    doThrow(unknown).when(command).replace(any(), any(), any(), any(), any(), any(), any(), any());
    assertThatThrownBy(() ->
            facade.replaceStream(
                () -> new java.io.ByteArrayInputStream(new byte[] {123, 125}), text -> input))
        .isSameAs(unknown);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-002-06")
  @Tag("BR-AUTH-03")
  void deniedReplacementDoesNotOpenPrivateBodyOrEnterCommand() {
    var guard = mock(FinanceActorGuard.class);
    var manager = mock(PlatformTransactionManager.class);
    var command = mock(ManageMeterReplacementHandler.class);
    when(guard.requirePreflight(Operation.FINANCE_METER_MANAGE))
        .thenThrow(new AccessDeniedException("Denied"));
    var facade = new ManageMeterReplacementResourceHandler(manager, guard, command);
    assertThatThrownBy(() ->
            facade.replaceStream(
                () -> {
                  throw new AssertionError("Body opened");
                },
                text -> {
                  throw new AssertionError("Parsed");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(manager, command);
  }

  @Test
  @Tag("AC-S2-F15-002-06")
  void protectedFinalChargesAreAnExplicitConflictAndRollback() {
    var guard = mock(FinanceActorGuard.class);
    var manager = mock(PlatformTransactionManager.class);
    var command = mock(ManageMeterReplacementHandler.class);
    var actor = UUID.randomUUID();
    when(guard.requirePreflight(Operation.FINANCE_METER_MANAGE)).thenReturn(actor);
    when(guard.requireMutation(Operation.FINANCE_METER_MANAGE)).thenReturn(actor);
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    when(command.replace(any(), any(), any(), any(), any(), any(), any(), any()))
        .thenThrow(
            new IllegalStateException(
                "Replacement affects finalized charges; linked correction required"));
    var facade = new ManageMeterReplacementResourceHandler(manager, guard, command);
    var input =
        new ManageMeterReplacementResourceHandler.Replace(
            UUID.randomUUID(),
            UUID.randomUUID(),
            UUID.randomUUID().toString(),
            UUID.randomUUID(),
            java.time.Instant.parse("2027-01-15T00:00:00Z"),
            UUID.randomUUID(),
            "Replacement");
    assertThatThrownBy(() ->
            facade.replaceStream(
                () ->
                    new java.io.ByteArrayInputStream(
                        "{}".getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                text -> input))
        .isInstanceOf(DomainException.class)
        .hasMessageContaining("Replacement conflicts");
    verify(manager).rollback(any());
  }
}
