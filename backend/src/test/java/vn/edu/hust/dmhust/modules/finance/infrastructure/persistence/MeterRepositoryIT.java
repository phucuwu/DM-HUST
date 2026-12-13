package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.MeterReadRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.MeterWriteRepositoryAdapter;
import vn.edu.hust.dmhust.support.SharedPostgres;

/** Repository tests use synthetic facts and the actual Finance schema on PostgreSQL. */
class MeterRepositoryIT {
  @Test
  @Tag("AC-S2-F15-002-01")
  void storeReadRollbackAndUniqueness() throws Exception {
    String url = FinanceSchemaFixtureSupport.database();
    var ds =
        new DriverManagerDataSource(
            url, SharedPostgres.CONTAINER.getUsername(), SharedPostgres.CONTAINER.getPassword());
    var jdbc = new NamedParameterJdbcTemplate(ds);
    var tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
    var read = new MeterReadRepositoryAdapter(jdbc);
    var write = new MeterWriteRepositoryAdapter(jdbc);
    assertThat(read.list(0, 20).total()).isZero();
    assertThat(read.list(0, 20).meters()).isEmpty();
    assertThatIllegalArgumentException().isThrownBy(() -> read.list(-1, 20));
    assertThatIllegalArgumentException().isThrownBy(() -> read.list(0, 101));
    var first =
        Meter.create(
            UUID.randomUUID(),
            Meter.Utility.ELECTRICITY,
            "kWh",
            "  E\u0301-01  ",
            new BigDecimal("999.125"));
    assertThatIllegalStateException().isThrownBy(() -> write.insert(first));
    assertThatThrownBy(() ->
            tx.executeWithoutResult(status -> {
              write.insert(first);
              throw new IllegalStateException("rollback");
            }))
        .isInstanceOf(IllegalStateException.class);
    assertThat(read.find(first.id())).isEmpty();
    tx.executeWithoutResult(status -> write.insert(first));
    var found = read.find(first.id()).orElseThrow();
    assertThat(found.id()).isEqualTo(first.id());
    assertThat(found.identifier()).isEqualTo(first.identifier());
    assertThat(found.normalizedIdentity()).isEqualTo(first.normalizedIdentity());
    assertThat(found.registerLimit()).isEqualByComparingTo(first.registerLimit());
    var duplicate = Meter.create(UUID.randomUUID(), Meter.Utility.ELECTRICITY, "kWh", "é-01", null);
    assertThatThrownBy(() -> tx.executeWithoutResult(status -> write.insert(duplicate)))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThat(read.find(duplicate.id())).isEmpty();
    var second = Meter.create(UUID.randomUUID(), Meter.Utility.WATER, "m3", "water-02", null);
    tx.executeWithoutResult(status -> write.insert(second));
    var expected =
        java.util.stream.Stream.of(first.id(), second.id())
            .sorted((a, b) -> {
              int hi = Long.compareUnsigned(a.getMostSignificantBits(), b.getMostSignificantBits());
              return hi != 0
                  ? hi
                  : Long.compareUnsigned(a.getLeastSignificantBits(), b.getLeastSignificantBits());
            })
            .toList();
    assertThat(read.list(0, 1).meters()).extracting(Meter::id).containsExactly(expected.get(0));
    assertThat(read.list(1, 1).meters()).extracting(Meter::id).containsExactly(expected.get(1));
    assertThat(read.list(2, 1).meters()).isEmpty();
    assertThat(read.list(2, 1).total()).isEqualTo(2L);
    assertThat(read.list(0, 1, java.util.Optional.empty(), true).meters())
        .extracting(Meter::id)
        .containsExactly(expected.get(1));
    var water = read.list(0, 20, java.util.Optional.of(Meter.Utility.WATER), false);
    assertThat(water.total()).isEqualTo(1L);
    assertThat(water.meters()).extracting(Meter::id).containsExactly(second.id());
    assertThat(read.list(5, 20, java.util.Optional.of(Meter.Utility.WATER), true).total())
        .isEqualTo(1L);
  }
}
