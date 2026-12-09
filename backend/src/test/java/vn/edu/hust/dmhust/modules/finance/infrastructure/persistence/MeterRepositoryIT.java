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
  }
}
