package vn.edu.hust.fixtures;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.platform.audit.ActorType;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;
import vn.edu.hust.dmhust.platform.web.ConflictException;

/**
 * Test-only audited operations on {@link FixtureItem}, the way a business module will use audit.
 */
@Service
public class AuditedFixtureService {

  public static final String EVENT = "FIXTURE_RENAMED";
  public static final String TARGET = "FIXTURE_ITEM";

  private final FixtureItemRepository items;
  private final AuditRecorder audit;
  private final AuditedOperations operations;

  public AuditedFixtureService(
      FixtureItemRepository items, AuditRecorder audit, AuditedOperations operations) {
    this.items = items;
    this.audit = audit;
    this.operations = operations;
  }

  /** A success: the change and its audit row commit together. */
  @Transactional
  public void rename(UUID id, String newName, UUID actorAccountId) {
    String old = renameItem(id, newName);
    audit.record(entry(actorAccountId, id, old, newName));
  }

  /** The audit call succeeds, then the transaction fails: nothing may remain. */
  @Transactional
  public void renameThenFail(UUID id, String newName, UUID actorAccountId) {
    String old = renameItem(id, newName);
    audit.record(entry(actorAccountId, id, old, newName));
    items.flush();
    throw new IllegalStateException("forced rollback after the audit call");
  }

  /**
   * A declared rejection: the change is made and flushed, then rejected. {@code rejections} lets
   * the test observe the moment the platform decides on the REJECTED row.
   */
  public void renameRejected(
      UUID id,
      String newName,
      UUID actorAccountId,
      Function<RuntimeException, Optional<AuditedOperations.Rejection>> rejections) {
    operations.run(
        () -> {
          renameItem(id, newName);
          items.flush();
          throw new ConflictException("FIXTURE_RENAME_BLOCKED", "This item cannot be renamed.");
        },
        rejections);
  }

  /** Builds the rejection a module would declare for {@link #renameRejected}. */
  public static Optional<AuditedOperations.Rejection> rejectionFor(
      RuntimeException e, UUID id, String newName, UUID actorAccountId) {
    if (e instanceof ConflictException conflict) {
      return Optional.of(
          new AuditedOperations.Rejection(
              entry(actorAccountId, id, null, newName), conflict.code()));
    }
    return Optional.empty();
  }

  /** An action without an account actor. */
  @Transactional
  public void recordWithoutAccount(ActorType type, UUID targetId) {
    audit.record(
        AuditEntry.withoutAccount(
            type, "FIXTURE_TOUCHED", TARGET, targetId.toString(), null, Map.of("touched", true)));
  }

  /** Runs an audited operation inside an existing transaction, which the platform must refuse. */
  @Transactional
  public void runInsideATransaction(UUID id) {
    operations.run(() -> renameItem(id, "nested"), e -> Optional.empty());
  }

  private String renameItem(UUID id, String newName) {
    FixtureItem item = items.findById(id).orElseThrow();
    String old = item.getName();
    item.rename(newName);
    return old;
  }

  private static AuditEntry entry(UUID actor, UUID id, String oldName, String newName) {
    return AuditEntry.byUser(
        actor,
        EVENT,
        TARGET,
        id.toString(),
        oldName == null ? null : Map.of("name", oldName),
        Map.of("name", newName));
  }
}
