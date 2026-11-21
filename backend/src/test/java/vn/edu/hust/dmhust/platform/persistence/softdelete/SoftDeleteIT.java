package vn.edu.hust.dmhust.platform.persistence.softdelete;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.Session;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.fixtures.ArchiveItem;
import vn.edu.hust.fixtures.ArchiveItemRepository;
import vn.edu.hust.fixtures.FixtureConfig;

/** AC-S1-F01-004-01 and 004-02 on PostgreSQL, with the test-only entity {@link ArchiveItem}. */
@Import(FixtureConfig.class)
class SoftDeleteIT extends PostgresIT {

  @Autowired ArchiveItemRepository items;
  @Autowired SoftDeleteBypass bypass;
  @Autowired EntityManager entityManager;
  @Autowired PlatformTransactionManager transactions;
  @Autowired JdbcTemplate jdbc;

  @Test
  @Tag("AC-S1-F01-004-01")
  void aDeletedRowIsAbsentFromEveryNormalQuery() {
    String name = "sd-" + UUID.randomUUID();
    UUID kept = save(name);
    UUID deleted = saveDeleted(name);

    // The row really is in the table, only marked.
    assertThat(
            jdbc.queryForObject(
                "SELECT is_deleted FROM archive_item WHERE id = ?", Boolean.class, deleted))
        .isTrue();

    assertThat(ids(items.listByPrefix(name))).containsExactly(kept);
    assertThat(ids(items.findByName(name))).containsExactly(kept);
    assertThat(items.findById(deleted)).isEmpty();
    assertThat(items.existsById(deleted)).isFalse();
    assertThat(items.findById(kept)).isPresent();
    assertThat(ids(items.findAll())).contains(kept).doesNotContain(deleted);
    // A load by id through the entity manager, the lowest level.
    assertThat(inTransaction(() -> entityManager.find(ArchiveItem.class, deleted))).isNull();
  }

  @Test
  @Tag("AC-S1-F01-004-02")
  void theBypassReturnsDeletedRows() {
    String name = "sd-" + UUID.randomUUID();
    UUID kept = save(name);
    UUID deleted = saveDeleted(name);

    assertThat(ids(bypass.includingDeleted(() -> items.findByName(name))))
        .containsExactlyInAnyOrder(kept, deleted);
    ArchiveItem found = bypass.includingDeleted(() -> items.findById(deleted).orElseThrow());
    assertThat(found.isDeleted()).isTrue();
    assertThat(found.getDeletedAt()).isNotNull();

    // Afterwards, normal queries filter again.
    assertThat(ids(items.findByName(name))).containsExactly(kept);
  }

  @Test
  @Tag("AC-S1-F01-004-02")
  void deletedRowsReadInTheBypassDoNotStayInTheCallersSession() {
    String name = "sd-" + UUID.randomUUID();
    UUID deleted = saveDeleted(name);

    Object afterBypass =
        inTransaction(() -> {
          bypass.includingDeleted(() -> items.findById(deleted).orElseThrow());
          // Same caller transaction and session: the deleted entity is not in its context.
          return items.findById(deleted).orElse(null);
        });
    assertThat(afterBypass).isNull();
  }

  @Test
  @Tag("AC-S1-F01-004-02")
  void whenTheBypassedReadsThrowTheSessionFiltersAgain() {
    String name = "sd-" + UUID.randomUUID();
    UUID kept = save(name);
    saveDeleted(name);

    // Public API: a failing bypass, then a normal query.
    assertThatThrownBy(() ->
            bypass.includingDeleted(() -> {
              assertThat(items.findByName(name)).hasSize(2);
              throw new IllegalStateException("bypassed reads failed");
            }))
        .hasMessage("bypassed reads failed");
    assertThat(ids(items.findByName(name))).containsExactly(kept);

    // The toggle itself, on one shared session, so the finally block is what is tested.
    List<UUID> sameSessionAfterFailure =
        inTransaction(() -> {
          Session session = entityManager.unwrap(Session.class);
          assertThatThrownBy(() ->
                  SoftDeleteBypass.withFilterDisabled(
                      session,
                      () -> {
                        assertThat(session.getEnabledFilter(SoftDeletableEntity.FILTER)).isNull();
                        throw new IllegalStateException("inner failure");
                      }))
              .hasMessage("inner failure");
          assertThat(session.getEnabledFilter(SoftDeletableEntity.FILTER)).isNotNull();
          return ids(items.findByName(name));
        });
    assertThat(sameSessionAfterFailure).containsExactly(kept);
  }

  @Test
  @Tag("AC-S1-F01-004-01")
  void aRowCanBeDeletedOnlyOnce() {
    ArchiveItem item = new ArchiveItem(UUID.randomUUID(), "once");
    item.markDeleted(UUID.randomUUID(), Instant.now());
    assertThatThrownBy(() -> item.markDeleted(UUID.randomUUID(), Instant.now()))
        .isInstanceOf(IllegalStateException.class);
  }

  private UUID save(String name) {
    return items.save(new ArchiveItem(UUID.randomUUID(), name)).getId();
  }

  private UUID saveDeleted(String name) {
    ArchiveItem item = new ArchiveItem(UUID.randomUUID(), name);
    item.markDeleted(UUID.randomUUID(), Instant.parse("2026-11-21T00:00:00Z"));
    return items.save(item).getId();
  }

  private <T> T inTransaction(java.util.function.Supplier<T> work) {
    return new TransactionTemplate(transactions).execute(status -> work.get());
  }

  private static List<UUID> ids(List<ArchiveItem> items) {
    return items.stream().map(ArchiveItem::getId).toList();
  }
}
