package vn.edu.hust.dmhust.modules.finance.application.tariff;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.transaction.*;
import org.springframework.transaction.support.*;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.port.read.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;

class ManageTariffHandlerTest {
  @AfterEach
  void clear() {
    TransactionSynchronizationManager.setActualTransactionActive(false);
  }

  @Test
  @Tag("AC-S2-F15-003-01")
  @Tag("AC-S2-F15-003-02")
  void futureAmendmentMustWaitForActualSourceGuardThenRecheckRevisionAndFreshMonth() {
    var manager = mock(PlatformTransactionManager.class);
    var requests = mock(RequestWriteRepository.class);
    var assignments = mock(MeterAssignmentReadRepository.class);
    var meters = mock(MeterWriteRepository.class);
    var tariffs = mock(TariffReadRepository.class);
    var protection = mock(TariffProtectedBasisRepository.class);
    var writes = mock(TariffWriteRepository.class);
    var origins = mock(SourceCorrectionWriteRepository.class);
    var before = Instant.parse("2027-01-31T16:59:59Z");
    var after = before.plusSeconds(2);
    var clock = mock(Clock.class);
    when(clock.instant()).thenReturn(before);
    var actor = UUID.randomUUID();
    var tariff = UUID.randomUUID();
    var assignment = UUID.randomUUID();
    var meter = UUID.randomUUID();
    var current =
        new UtilityTariff.Rate(
            assignment, Meter.Utility.WATER, LocalDate.of(2027, 2, 1), BigDecimal.TEN, 1, false);
    when(manager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    TransactionSynchronizationManager.setActualTransactionActive(true);
    when(requests.claim(any())).thenReturn(Optional.empty());
    when(tariffs.find(tariff)).thenReturn(Optional.of(current));
    when(assignments.find(assignment))
        .thenReturn(
            Optional.of(
                new MeterAssignmentReadRepository.Current(
                    assignment,
                    new MeterAssignmentReadRepository.Revision(
                        UUID.randomUUID(),
                        1,
                        new MeterAssignmentPolicy.Assignment(
                            meter,
                            UUID.randomUUID(),
                            Meter.Utility.WATER,
                            before.minusSeconds(100),
                            null),
                        UUID.randomUUID(),
                        before.minusSeconds(100),
                        actor,
                        null,
                        null))));
    when(meters.lock(Set.of(meter)))
        .thenAnswer(call -> {
          when(clock.instant()).thenReturn(after);
          return Set.of(meter);
        });
    var handler =
        new ManageTariffHandler(
            manager,
            clock,
            ZoneId.of("Asia/Ho_Chi_Minh"),
            requests,
            assignments,
            meters,
            tariffs,
            protection,
            writes,
            origins,
            JsonMapper.builder().build(),
            entry -> {});
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            handler.amendFuture(
                actor,
                UUID.randomUUID(),
                tariff,
                1,
                UUID.randomUUID(),
                false,
                BigDecimal.ONE,
                UUID.randomUUID(),
                "Amendment"));
    verify(meters).lock(Set.of(meter));
    verify(tariffs, times(2)).find(tariff);
    verifyNoInteractions(writes, origins);
    verify(requests, never()).complete(any(), any());
  }
}
