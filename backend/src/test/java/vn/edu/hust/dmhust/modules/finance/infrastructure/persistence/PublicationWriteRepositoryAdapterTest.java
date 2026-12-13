package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigInteger;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.PublicationWriteRepositoryAdapter;

class PublicationWriteRepositoryAdapterTest {
  @AfterEach
  void resetTransactionContext() {
    TransactionSynchronizationManager.setActualTransactionActive(false);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(false);
  }

  @Test
  @Tag("AC-S2-F15-008-01")
  void receiptLowersDebtAndReversalRestoresItWithBoundedSignedMoney() {
    UUID id = UUID.randomUUID();
    assertThat(new Posting(id, id, Kind.RECEIPT, BigInteger.valueOf(-100), id, id).signedAmount())
        .isEqualTo(BigInteger.valueOf(-100));
    assertThat(new Posting(id, id, Kind.REVERSAL, BigInteger.valueOf(100), id, id).signedAmount())
        .isEqualTo(BigInteger.valueOf(100));
    for (var kind : List.of(Kind.ORIGINAL, Kind.ADJUSTMENT, Kind.RECEIPT, Kind.REVERSAL))
      assertThatIllegalArgumentException()
          .isThrownBy(() -> new Posting(id, id, kind, BigInteger.ZERO, id, id));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new Posting(id, id, Kind.RECEIPT, BigInteger.ONE, id, id));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new Posting(id, id, Kind.ORIGINAL, BigInteger.ONE.negate(), id, id));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new Posting(id, id, Kind.ADJUSTMENT, BigInteger.TEN.pow(28), id, id));
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new Posting(id, null, Kind.NO_CHARGE_RESULT, BigInteger.ONE, id, id));
  }

  @Test
  @Tag("AC-S2-F15-006-06")
  void internalResultPublicationNeverReferencesAnInvoiceOrCarriesMoney() {
    var id = UUID.randomUUID();
    for (var kind : List.of(Kind.NO_CHARGE_RESULT, Kind.RESULT_STATE_CHANGED)) {
      assertThat(new Posting(id, null, kind, BigInteger.ZERO, id, id).invoiceId()).isNull();
      assertThatIllegalArgumentException()
          .isThrownBy(() -> new Posting(id, id, kind, BigInteger.ZERO, id, id));
      assertThatIllegalArgumentException()
          .isThrownBy(() -> new Posting(id, null, kind, BigInteger.ONE, id, id));
    }
  }

  @Test
  @Tag("AC-S2-F15-006-06")
  void missingTransactionNeverClaimsPublicationFence() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var write = new PublicationWriteRepositoryAdapter(jdbc);
    assertThatIllegalStateException()
        .isThrownBy(() -> write.publish(List.of(), List.of(), Instant.EPOCH));
    verifyNoInteractions(jdbc);
  }

  @Test
  @Tag("AC-S2-F15-006-06")
  void readOnlyTransactionNeverClaimsPublicationFence() {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    TransactionSynchronizationManager.setActualTransactionActive(true);
    TransactionSynchronizationManager.setCurrentTransactionReadOnly(true);
    assertThatIllegalStateException()
        .isThrownBy(() ->
            new PublicationWriteRepositoryAdapter(jdbc)
                .publish(List.of(), List.of(), Instant.EPOCH));
    verifyNoInteractions(jdbc);
  }
}
