package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.io.ByteArrayInputStream;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.*;
import org.springframework.transaction.support.SimpleTransactionStatus;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

class ManageFinancialReferenceHandlerTest {
  private final FinanceActorGuard actors = mock(FinanceActorGuard.class);
  private final PlatformTransactionManager manager = mock(PlatformTransactionManager.class);
  private final RequestWriteRepository requests = mock(RequestWriteRepository.class);
  private final FinancialReferenceWriteRepository writes =
      mock(FinancialReferenceWriteRepository.class);
  private final FinancialReferenceReadRepository references =
      mock(FinancialReferenceReadRepository.class);
  private final PostedBalanceReadRepository balances = mock(PostedBalanceReadRepository.class);
  private final ManageFinancialReferenceHandler handler =
      new ManageFinancialReferenceHandler(
          manager,
          actors,
          Clock.systemUTC(),
          requests,
          writes,
          references,
          balances,
          JsonMapper.builder().build());

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void forbiddenCallerCannotOpenTheReferenceBodyOrCaptureACut() {
    when(actors.requirePreflight(Operation.FINANCE_INVOICE_READ))
        .thenThrow(new AccessDeniedException("Denied"));
    assertThatThrownBy(() ->
            handler.createStream(
                () -> {
                  throw new AssertionError("No body read");
                },
                text -> {
                  throw new AssertionError("No parse");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(manager, requests, writes, references, balances);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void changedActorAfterIoRollsBackBeforeParsingOrCapturing() {
    when(actors.requirePreflight(Operation.FINANCE_INVOICE_READ)).thenReturn(UUID.randomUUID());
    when(actors.requireMutation(Operation.FINANCE_INVOICE_READ)).thenReturn(UUID.randomUUID());
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    assertThatThrownBy(() ->
            handler.createStream(
                () -> new ByteArrayInputStream(new byte[] {65}),
                text -> {
                  throw new AssertionError("No parse");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verify(manager).rollback(any());
    verifyNoInteractions(requests, writes, references, balances);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void internalReferenceResolutionAlsoAuthorizesBeforeScopeParsing() {
    when(actors.requirePreflight(Operation.FINANCE_INVOICE_READ))
        .thenThrow(new AccessDeniedException("Denied"));
    assertThatThrownBy(() ->
            new ReadFinancialReferenceHandler(actors, references)
                .resolve(() -> {
                  throw new AssertionError("No parse");
                }))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(references);
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void referenceAcquisitionCannotJoinAnExternalOrLastTierTransaction() {
    org.springframework.transaction.support.TransactionSynchronizationManager
        .setActualTransactionActive(true);
    try {
      assertThatIllegalStateException()
          .isThrownBy(() ->
              handler.createStream(
                  () -> {
                    throw new AssertionError("No body");
                  },
                  text -> {
                    throw new AssertionError("No parse");
                  }));
      assertThatIllegalStateException().isThrownBy(handler::captureForRead);
      verifyNoInteractions(actors, manager, requests, writes, references, balances);
    } finally {
      org.springframework.transaction.support.TransactionSynchronizationManager
          .setActualTransactionActive(false);
    }
  }
}
