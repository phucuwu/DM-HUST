package vn.edu.hust.dmhust.modules.finance.application;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.security.access.AccessDeniedException;
import vn.edu.hust.dmhust.modules.finance.application.authorization.FinanceActorGuard;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadBillingHandler;
import vn.edu.hust.dmhust.modules.finance.application.metering.ReadMeteringHandler;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.application.tariff.ReadTariffHandler;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingImport.*;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;

class FinanceReadHandlersTest {
  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-003-02")
  @Tag("AC-S2-F15-006-04")
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  void delegatesResourceAndHistoryReadsAndPaginatesRetainedImportRowDiagnostics() {
    var importReads = mock(ImportReadRepository.class);
    var readingReads = mock(ReadingReadRepository.class);
    var meteringHandler =
        new ReadMeteringHandler(mock(FinanceActorGuard.class), importReads, readingReads);
    var importId = UUID.randomUUID();
    var rows =
        List.of(
            new RowReport(0, Status.VALID, null),
            new RowReport(1, Status.DUPLICATE, null),
            new RowReport(2, Status.EXCEPTION, "INVALID_VALUE"));
    var imp =
        new ReadingImport(
            importId,
            null,
            UUID.randomUUID(),
            "a".repeat(64),
            UUID.randomUUID(),
            Instant.parse("2026-12-01T00:00:00Z"),
            1L,
            Outcome.EXCEPTION,
            null,
            null,
            rows);
    when(importReads.find(importId)).thenReturn(Optional.of(imp));
    assertThat(meteringHandler.findImport(importId)).contains(imp);
    var page0 = meteringHandler.readImportRows(importId, 0, 2).orElseThrow();
    assertThat(page0.rows()).containsExactly(rows.get(0), rows.get(1));
    assertThat(page0.total()).isEqualTo(3L);
    var page1 = meteringHandler.readImportRows(importId, 1, 2).orElseThrow();
    assertThat(page1.rows()).containsExactly(rows.get(2));
    var beyond = meteringHandler.readImportRows(importId, 5, 2).orElseThrow();
    assertThat(beyond.rows()).isEmpty();
    assertThatIllegalArgumentException()
        .isThrownBy(() -> meteringHandler.readImportRows(importId, -1, 20));
    assertThat(meteringHandler.findReading(UUID.randomUUID())).isEmpty();
    assertThat(meteringHandler.readReadingHistory(UUID.randomUUID(), 0, 20)).isEmpty();

    var tariffReads = mock(TariffReadRepository.class);
    var tariffHistory = mock(TariffHistoryReadRepository.class);
    var tariffHandler =
        new ReadTariffHandler(mock(FinanceActorGuard.class), tariffReads, tariffHistory);
    var tariffId = UUID.randomUUID();
    var rate =
        new UtilityTariff.Rate(
            UUID.randomUUID(),
            Meter.Utility.ELECTRICITY,
            LocalDate.of(2027, 1, 1),
            new BigDecimal("3500"),
            1L,
            false);
    when(tariffReads.find(tariffId)).thenReturn(Optional.of(rate));
    assertThat(tariffHandler.findTariff(tariffId)).contains(rate);
    assertThat(tariffHandler.readTariffHistory(tariffId, 0, 20)).isEmpty();

    var resultReads = mock(MonthResultReadRepository.class);
    var adjustmentReads = mock(AdjustmentReadRepository.class);
    var billingHandler =
        new ReadBillingHandler(mock(FinanceActorGuard.class), resultReads, adjustmentReads);
    assertThat(billingHandler.findMonthResult(UUID.randomUUID())).isEmpty();
    assertThat(billingHandler.readMonthResultHistory(UUID.randomUUID(), 0, 20)).isEmpty();
    assertThat(billingHandler.readInvoiceAdjustments(UUID.randomUUID(), 0, 20)).isEmpty();
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-003-02")
  @Tag("AC-S2-F15-006-04")
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void authorizationPrecedesEveryReadAndRevealsNoExistenceOrDiagnostics() {
    var actors = mock(FinanceActorGuard.class);
    when(actors.requireRead(any())).thenThrow(new AccessDeniedException("denied"));
    var imports = mock(ImportReadRepository.class);
    var readings = mock(ReadingReadRepository.class);
    var tariffs = mock(TariffReadRepository.class);
    var tariffHistory = mock(TariffHistoryReadRepository.class);
    var results = mock(MonthResultReadRepository.class);
    var adjustments = mock(AdjustmentReadRepository.class);
    var metering = new ReadMeteringHandler(actors, imports, readings);
    var tariff = new ReadTariffHandler(actors, tariffs, tariffHistory);
    var billing = new ReadBillingHandler(actors, results, adjustments);
    var queries =
        List.<Runnable>of(
            () -> metering.findImport(null),
            () -> metering.readImportRows(null, -1, 101),
            () -> metering.findReading(null),
            () -> metering.readReadingHistory(null, -1, 101),
            () -> tariff.findTariff(null),
            () -> tariff.readTariffHistory(null, -1, 101),
            () -> billing.findMonthResult(null),
            () -> billing.readMonthResultHistory(null, -1, 101),
            () -> billing.readInvoiceAdjustments(null, -1, 101));
    for (var query : queries)
      assertThatThrownBy(query::run).isInstanceOf(AccessDeniedException.class);
    verifyNoInteractions(imports, readings, tariffs, tariffHistory, results, adjustments);
    verify(actors, times(4)).requireRead(Operation.FINANCE_READING_READ);
    verify(actors, times(2)).requireRead(Operation.FINANCE_TARIFF_READ);
    verify(actors, times(2)).requireRead(Operation.FINANCE_BILLING_READ);
    verify(actors).requireRead(Operation.FINANCE_INVOICE_READ);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  @Tag("AC-S2-F15-002-08")
  @Tag("AC-S2-F15-003-02")
  @Tag("AC-S2-F15-006-04")
  @Tag("AC-S2-F15-007-01")
  @Tag("AC-S2-F15-007-02")
  void allHistoryQueriesRejectUnboundedPagesBeforeDataAccess() {
    var actors = mock(FinanceActorGuard.class);
    var imports = mock(ImportReadRepository.class);
    var readings = mock(ReadingReadRepository.class);
    var tariffs = mock(TariffReadRepository.class);
    var tariffHistory = mock(TariffHistoryReadRepository.class);
    var results = mock(MonthResultReadRepository.class);
    var adjustments = mock(AdjustmentReadRepository.class);
    var metering = new ReadMeteringHandler(actors, imports, readings);
    var tariff = new ReadTariffHandler(actors, tariffs, tariffHistory);
    var billing = new ReadBillingHandler(actors, results, adjustments);
    var id = UUID.randomUUID();
    for (var bounds : List.of(new int[] {-1, 20}, new int[] {0, 0}, new int[] {0, 101})) {
      var queries =
          List.<Runnable>of(
              () -> metering.readImportRows(id, bounds[0], bounds[1]),
              () -> metering.readReadingHistory(id, bounds[0], bounds[1]),
              () -> tariff.readTariffHistory(id, bounds[0], bounds[1]),
              () -> billing.readMonthResultHistory(id, bounds[0], bounds[1]),
              () -> billing.readInvoiceAdjustments(id, bounds[0], bounds[1]));
      for (var query : queries) assertThatIllegalArgumentException().isThrownBy(query::run);
    }
    verifyNoInteractions(imports, readings, tariffs, tariffHistory, results, adjustments);
  }
}
