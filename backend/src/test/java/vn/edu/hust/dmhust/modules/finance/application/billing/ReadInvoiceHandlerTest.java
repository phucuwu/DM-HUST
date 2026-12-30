package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.port.read.InvoiceSnapshotReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.FinancialReadReference;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.error.DomainException;

class ReadInvoiceHandlerTest {
  private final FinanceActorGuard actors = mock(FinanceActorGuard.class);
  private final InvoiceSnapshotReadRepository invoices = mock(InvoiceSnapshotReadRepository.class);
  private final ReadFinancialReferenceHandler references =
      mock(ReadFinancialReferenceHandler.class);
  private final ManageFinancialReferenceHandler captures =
      mock(ManageFinancialReferenceHandler.class);
  private final ReadInvoiceHandler handler =
      new ReadInvoiceHandler(
          actors, invoices, references, captures, new InvoiceLineBasisDecoder(new ObjectMapper()));

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void authorizationPrecedesParsingAndAnyReferenceAcquisition() {
    when(actors.requireRead(Operation.FINANCE_INVOICE_READ))
        .thenThrow(new AccessDeniedException("Denied"));
    assertThatThrownBy(() ->
            handler.read(() -> {
              throw new AssertionError("parsed");
            }))
        .isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(invoices, references, captures);
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void mutuallyExclusiveReferenceSelectorsRejectBeforeCaptureOrRead() {
    assertThatThrownBy(() ->
            handler.read(() ->
                new ReadInvoiceHandler.Query(
                    null,
                    null,
                    null,
                    0,
                    20,
                    InvoiceSnapshotReadRepository.Sort.ID_ASC,
                    UUID.randomUUID(),
                    Instant.now())))
        .isInstanceOf(DomainException.class);
    verifyNoInteractions(invoices, references, captures);
  }

  @Test
  @Tag("AC-S2-F15-008-03")
  void absentDetailUsesNotFoundWhileEmptyCollectionRetainsItsExactReference() {
    var at = Instant.parse("2027-01-01T00:00:00Z");
    var ref = new FinancialReadReference(UUID.randomUUID(), at, 1, "0".repeat(64), at, null);
    when(captures.captureForRead()).thenReturn(ref);
    when(invoices.read(any(), any(), any(), any(), anyInt(), anyInt(), any()))
        .thenReturn(new InvoiceSnapshotReadRepository.Page(List.of(), 0, 0, 20, true));
    var result =
        handler.read(() ->
            new ReadInvoiceHandler.Query(
                null, null, null, 0, 20, InvoiceSnapshotReadRepository.Sort.ID_ASC, null, null));
    assertThat(result.reference()).isEqualTo(ref);
    assertThat(result.items()).isEmpty();
    assertThatThrownBy(() ->
            handler.read(() ->
                new ReadInvoiceHandler.Query(
                    UUID.randomUUID(),
                    null,
                    null,
                    0,
                    20,
                    InvoiceSnapshotReadRepository.Sort.ID_ASC,
                    null,
                    null)))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.code()).isEqualTo("NOT_FOUND"));
  }
}
