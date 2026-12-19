package vn.edu.hust.dmhust.modules.finance.application.tariff;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.*;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.*;
import org.springframework.transaction.support.SimpleTransactionStatus;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.DomainException;

class ManageTariffResourceHandlerTest {
  private final FinanceActorGuard actors = mock(FinanceActorGuard.class);
  private final ManageTariffHandler commands = mock(ManageTariffHandler.class);
  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
  private final ManageTariffResourceHandler handler =
      new ManageTariffResourceHandler(manager, actors, commands);

  @Test
  @Tag("AC-S2-F15-003-02")
  void translatedEvidenceRejectionIsConflictWhileUnknownFailurePropagates() {
    var actor = UUID.randomUUID();
    when(actors.requirePreflight(Operation.FINANCE_TARIFF_MANAGE)).thenReturn(actor);
    when(actors.requireMutation(Operation.FINANCE_TARIFF_MANAGE)).thenReturn(actor);
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    var input =
        new ManageTariffResourceHandler.Amend(
            UUID.randomUUID(),
            0,
            UUID.randomUUID(),
            false,
            java.math.BigDecimal.ONE,
            UUID.randomUUID(),
            "Correction");
    var evidence =
        new InvalidDataAccessApiUsageException(
            "translated",
            new IllegalArgumentException("Missing, wrong-purpose or later correction evidence"));
    when(commands.amendFuture(
            any(), any(), any(), anyLong(), any(), anyBoolean(), any(), any(), any()))
        .thenThrow(evidence);
    assertThatThrownBy(() ->
            handler.amendStream(
                UUID.randomUUID().toString(),
                () -> new ByteArrayInputStream(new byte[] {123, 125}),
                text -> input))
        .isInstanceOfSatisfying(
            DomainException.class,
            error -> assertThat(error.code()).isEqualTo("EVIDENCE_CONFLICT"));
    var unknown =
        new InvalidDataAccessApiUsageException(
            "translated", new IllegalArgumentException("Private repository failure"));
    doThrow(unknown)
        .when(commands)
        .amendFuture(any(), any(), any(), anyLong(), any(), anyBoolean(), any(), any(), any());
    assertThatThrownBy(() ->
            handler.amendStream(
                UUID.randomUUID().toString(),
                () -> new ByteArrayInputStream(new byte[] {123, 125}),
                text -> input))
        .isSameAs(unknown);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-003-02")
  @Tag("BR-AUTH-03")
  void deniedAmendmentDoesNotReadUntrustedInput() {
    when(actors.requirePreflight(Operation.FINANCE_TARIFF_MANAGE))
        .thenThrow(new AccessDeniedException("Denied"));
    assertThatThrownBy(() ->
            handler.amendStream(
                UUID.randomUUID().toString(),
                () -> {
                  throw new AssertionError("Input opened");
                },
                s -> {
                  throw new AssertionError("Input parsed");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(manager, commands);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-003-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void deniedTariffOperationNeverOpensTheBodyOrClaimsARequest() {
    when(actors.requirePreflight(Operation.FINANCE_TARIFF_MANAGE))
        .thenThrow(new AccessDeniedException("Denied"));
    assertThatThrownBy(() ->
            handler.createStream(
                () -> {
                  throw new AssertionError("Body must remain unopened");
                },
                s -> {
                  throw new AssertionError("Must not parse");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(manager, commands);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-003-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void freshRevocationAfterBoundedIoRollsBackBeforeParsingOrScheduling() {
    var consumed = new AtomicBoolean();
    when(actors.requirePreflight(Operation.FINANCE_TARIFF_MANAGE)).thenReturn(UUID.randomUUID());
    when(manager.getTransaction(any()))
        .thenAnswer(i -> {
          assertThat(consumed).isTrue();
          return new SimpleTransactionStatus();
        });
    when(actors.requireMutation(Operation.FINANCE_TARIFF_MANAGE))
        .thenThrow(new AccessDeniedException("Revoked"));
    var source =
        new ByteArrayInputStream(new byte[] {65}) {
          public byte[] readNBytes(int n) throws IOException {
            consumed.set(true);
            return super.readNBytes(n);
          }
        };
    assertThatThrownBy(() ->
            handler.createStream(
                () -> source,
                s -> {
                  throw new AssertionError("Must not parse revoked input");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verify(manager).rollback(any());
    verifyNoInteractions(commands);
  }
}
