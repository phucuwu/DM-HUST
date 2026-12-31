package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.*;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.finance.application.port.read.PostedBalanceReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PostedBalanceQueryAdapter;

class PostedBalanceQueryAdapterTest {
  private final BalanceReference ref = new BalanceReference(Instant.EPOCH, 0);

  @Test
  @Tag("AC-S2-F15-008-05")
  void ordinaryAndReportLimitsAreDistinctAndInvalidRequestsNeverReachTheProducer() {
    var repo = mock(PostedBalanceReadRepository.class);
    var query = new PostedBalanceQueryAdapter(repo);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> query.readAt(ref, BalanceFilter.all(), Optional.empty(), 101));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> query.readReportAt(ref, BalanceFilter.all(), Optional.empty(), 15001));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> query.dueOn(LocalDate.of(2026, 12, 1), ref, Optional.empty(), 0));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> query.dueRowsOn(LocalDate.of(2026, 12, 1), ref, Optional.empty(), 0));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> query.dueRowsOn(LocalDate.of(2026, 12, 1), ref, Optional.empty(), 15001));
    var key = new InvoiceKey(LocalDate.of(2026, 12, 1), new UUID(0, 1), new UUID(0, 2));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> query.reportRowsAfter(ref, BalanceFilter.all(), key, 0));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> query.reportRowsAfter(ref, BalanceFilter.all(), key, 15001));
    verifyNoInteractions(repo);
  }

  @Test
  @Tag("AC-S2-F15-008-01")
  @Tag("BR-S2-PAY-02")
  void reminderReadersUseTheSamePostedBasisAndOriginalDueDateBoundary() {
    var repo = mock(PostedBalanceReadRepository.class);
    var query = new PostedBalanceQueryAdapter(repo);
    var date = LocalDate.of(2026, 12, 1);
    query.dueOn(date, ref, Optional.empty(), 10);
    query.firstOverdueOn(date.plusDays(1), ref, Optional.empty(), 10);
    verify(repo, times(2))
        .read(ref, BalanceFilter.outstanding(), Optional.empty(), 10, Optional.of(date));
    query.dueRowsOn(date, ref, Optional.empty(), 5000);
    query.firstOverdueRowsOn(date.plusDays(1), ref, Optional.empty(), 5000);
    verify(repo, times(2))
        .readRows(ref, BalanceFilter.outstanding(), Optional.empty(), 5000, Optional.of(date));
  }
}
