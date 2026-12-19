package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.AdjustmentAtReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.FinancialReadReference;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.DomainException;

class ReadInvoiceAdjustmentHandlerTest {
  private final FinanceActorGuard actors = mock(FinanceActorGuard.class);
  private final AdjustmentAtReadRepository adjustments = mock(AdjustmentAtReadRepository.class);
  private final ReadFinancialReferenceHandler references =
      mock(ReadFinancialReferenceHandler.class);
  private final ManageFinancialReferenceHandler commands =
      mock(ManageFinancialReferenceHandler.class);
  private final ReadInvoiceAdjustmentHandler handler =
      new ReadInvoiceAdjustmentHandler(actors, adjustments, references, commands);

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void deniedCallerCannotParseOrAllocateAReference() {
    doThrow(new AccessDeniedException("Denied"))
        .when(actors)
        .requireRead(Operation.FINANCE_INVOICE_READ);
    assertThatThrownBy(() ->
            handler.read(() -> {
              throw new AssertionError("No parse");
            }))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(adjustments, references, commands);
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-008-03")
  void unknownAtTheRequestedCutIsNotAnEmptyHistoryForAKnownInvoice() {
    var id = UUID.randomUUID();
    var ref = UUID.randomUUID();
    when(references.resolve(any()))
        .thenReturn(
            new FinancialReadReference(ref, Instant.EPOCH, 0, "a".repeat(64), Instant.EPOCH, null));
    when(adjustments.history(any(), any(), anyInt(), anyInt(), any())).thenReturn(Optional.empty());
    assertThatThrownBy(() ->
            handler.read(() ->
                new ReadInvoiceAdjustmentHandler.Query(
                    id, 0, 20, AdjustmentAtReadRepository.Sort.POSTED_ASC, ref)))
        .isInstanceOf(DomainException.class);
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-008-03")
  void implicitReadRetainsAndReturnsTheActualReferenceExactlyOnce() {
    var id = UUID.randomUUID();
    var ref =
        new FinancialReadReference(
            UUID.randomUUID(), Instant.EPOCH, 0, "a".repeat(64), Instant.EPOCH, null);
    when(commands.captureForRead()).thenReturn(ref);
    var page = new AdjustmentAtReadRepository.Page(id, List.of(), 0, 0, 20);
    when(adjustments.history(any(), any(), anyInt(), anyInt(), any()))
        .thenReturn(Optional.of(page));
    var result =
        handler.read(() ->
            new ReadInvoiceAdjustmentHandler.Query(
                id, 0, 20, AdjustmentAtReadRepository.Sort.POSTED_ASC, null));
    assertThat(result.reference()).isEqualTo(ref);
    assertThat(result.page()).isEqualTo(page);
    verify(commands, times(1)).captureForRead();
    verifyNoInteractions(references);
  }

  @Test
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-008-03")
  void suppliedReferenceCannotBeRecapturedOrMixedWithAForeignInvoice() {
    var id = UUID.randomUUID();
    var ref = UUID.randomUUID();
    when(references.resolve(any()))
        .thenReturn(
            new FinancialReadReference(ref, Instant.EPOCH, 0, "a".repeat(64), Instant.EPOCH, null));
    when(adjustments.history(any(), any(), anyInt(), anyInt(), any()))
        .thenReturn(
            Optional.of(
                new AdjustmentAtReadRepository.Page(UUID.randomUUID(), List.of(), 0, 0, 20)));
    assertThatIllegalStateException()
        .isThrownBy(() ->
            handler.read(() ->
                new ReadInvoiceAdjustmentHandler.Query(
                    id, 0, 20, AdjustmentAtReadRepository.Sort.POSTED_ASC, ref)));
    verifyNoInteractions(commands);
  }
}
