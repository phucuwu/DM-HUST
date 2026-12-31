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

  @Test
  void publishBatchesAllLedgerAndOutcomeRowsInSingleUnnestStatementEach() throws Exception {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var ops = mock(org.springframework.jdbc.core.JdbcOperations.class);
    var connection = mock(java.sql.Connection.class);
    var ledgerPs = mock(java.sql.PreparedStatement.class);
    var outcomePs = mock(java.sql.PreparedStatement.class);
    var array = mock(java.sql.Array.class);
    var sqls = new ArrayList<String>();
    var capturedArrays = new ArrayList<Object[]>();
    when(jdbc.getJdbcOperations()).thenReturn(ops);
    when(jdbc.queryForObject(
            anyString(),
            any(org.springframework.jdbc.core.namedparam.SqlParameterSource.class),
            any(org.springframework.jdbc.core.RowMapper.class)))
        .thenReturn(new Published(4L, Instant.parse("2026-12-01T00:00:00Z"), 10L, 20L));
    when(ops.execute(any(org.springframework.jdbc.core.ConnectionCallback.class)))
        .thenAnswer(inv -> {
          org.springframework.jdbc.core.ConnectionCallback<?> cb = inv.getArgument(0);
          return cb.doInConnection(connection);
        });
    when(connection.prepareStatement(anyString()))
        .thenAnswer(inv -> {
          String sql = inv.getArgument(0);
          sqls.add(sql);
          return sql.contains("finance_ledger_event") ? ledgerPs : outcomePs;
        });
    when(connection.createArrayOf(anyString(), any(Object[].class)))
        .thenAnswer(inv -> {
          capturedArrays.add(inv.getArgument(1));
          return array;
        });
    when(ledgerPs.executeUpdate()).thenReturn(250);
    when(outcomePs.executeUpdate()).thenReturn(500);
    when(jdbc.update(
            anyString(), any(org.springframework.jdbc.core.namedparam.SqlParameterSource.class)))
        .thenReturn(1);

    var actor = UUID.randomUUID();
    var postings = new ArrayList<Posting>();
    var outcomes = new ArrayList<Outcome>();
    for (int i = 0; i < 250; i++) {
      var invoice = UUID.randomUUID();
      postings.add(
          new Posting(UUID.randomUUID(), invoice, Kind.ORIGINAL, BigInteger.TEN, invoice, actor));
      outcomes.add(
          new Outcome(
              UUID.randomUUID(),
              invoice,
              "5",
              actor,
              actor,
              "STUDENT",
              "INVOICE_ISSUED",
              Stream.NOTICE,
              null,
              "INVOICE",
              invoice.toString()));
      outcomes.add(
          new Outcome(
              UUID.randomUUID(),
              invoice,
              "5",
              actor,
              null,
              "ACCOMMODATION",
              "FINANCIAL_READINESS_CHANGED",
              Stream.READINESS,
              null,
              "INVOICE",
              invoice.toString()));
    }

    TransactionSynchronizationManager.setActualTransactionActive(true);
    var published =
        new PublicationWriteRepositoryAdapter(jdbc)
            .publish(postings, outcomes, Instant.parse("2026-12-01T00:00:05Z"));

    assertThat(published)
        .isEqualTo(new Published(5L, Instant.parse("2026-12-01T00:00:05Z"), 260L, 270L));
    assertThat(sqls).hasSize(2);
    assertThat(sqls.get(0)).contains("INSERT INTO finance_ledger_event").contains("UNNEST");
    assertThat(sqls.get(1)).contains("INSERT INTO finance_outcome").contains("UNNEST");
    verify(ledgerPs, times(1)).executeUpdate();
    verify(outcomePs, times(1)).executeUpdate();
    // Ordinals are sequential 0..249 in the 7th array (index 6)
    assertThat(capturedArrays.get(6)).hasSize(250);
    assertThat(capturedArrays.get(6)[0]).isEqualTo(0);
    assertThat(capturedArrays.get(6)[249]).isEqualTo(249);
  }

  @Test
  void publishFailsWhenInsertedRowCountDoesNotMatchBatchSize() throws Exception {
    var jdbc = mock(NamedParameterJdbcOperations.class);
    var ops = mock(org.springframework.jdbc.core.JdbcOperations.class);
    var connection = mock(java.sql.Connection.class);
    var ps = mock(java.sql.PreparedStatement.class);
    when(jdbc.getJdbcOperations()).thenReturn(ops);
    when(jdbc.queryForObject(
            anyString(),
            any(org.springframework.jdbc.core.namedparam.SqlParameterSource.class),
            any(org.springframework.jdbc.core.RowMapper.class)))
        .thenReturn(new Published(0L, Instant.EPOCH, 0L, 0L));
    when(ops.execute(any(org.springframework.jdbc.core.ConnectionCallback.class)))
        .thenAnswer(inv -> {
          org.springframework.jdbc.core.ConnectionCallback<?> cb = inv.getArgument(0);
          return cb.doInConnection(connection);
        });
    when(connection.prepareStatement(anyString())).thenReturn(ps);
    when(connection.createArrayOf(anyString(), any(Object[].class)))
        .thenReturn(mock(java.sql.Array.class));
    when(ps.executeUpdate()).thenReturn(1);

    var actor = UUID.randomUUID();
    var p1 =
        new Posting(
            UUID.randomUUID(),
            null,
            Kind.NO_CHARGE_RESULT,
            BigInteger.ZERO,
            UUID.randomUUID(),
            actor);
    var p2 =
        new Posting(
            UUID.randomUUID(),
            null,
            Kind.NO_CHARGE_RESULT,
            BigInteger.ZERO,
            UUID.randomUUID(),
            actor);
    TransactionSynchronizationManager.setActualTransactionActive(true);
    assertThatIllegalStateException()
        .isThrownBy(() ->
            new PublicationWriteRepositoryAdapter(jdbc)
                .publish(List.of(p1, p2), List.of(), Instant.parse("2026-12-01T00:00:00Z")))
        .withMessageContaining("Expected 2 ledger events inserted, got 1");
  }
}
