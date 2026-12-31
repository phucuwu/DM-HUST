package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.*;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import vn.edu.hust.dmhust.modules.finance.contract.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PostedBalanceReadRepositoryAdapter;

class PostedBalanceReadRepositoryAdapterTest {
  @Test
  @Tag("AC-S2-F15-008-03")
  void futureReferencesCannotReadOrCaptureBeforeDatabaseAccess() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var repo =
        new PostedBalanceReadRepositoryAdapter(jdbc, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
    var future = new BalanceReference(Instant.EPOCH.plusSeconds(1), 0);
    assertThatIllegalArgumentException().isThrownBy(() -> repo.capture(future.asOf()));
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> repo.read(future, BalanceFilter.all(), Optional.empty(), 1, Optional.empty()));
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            repo.readRows(future, BalanceFilter.all(), Optional.empty(), 1, Optional.empty()));
    verifyNoInteractions(jdbc);
  }

  @Test
  @Tag("AC-S2-F15-008-04")
  void missingPublicationProducerCannotBecomeAnEmptySuccessfulZeroReference() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var repo =
        new PostedBalanceReadRepositoryAdapter(jdbc, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
    assertThatIllegalStateException().isThrownBy(() -> repo.capture(Instant.EPOCH));
  }
}
