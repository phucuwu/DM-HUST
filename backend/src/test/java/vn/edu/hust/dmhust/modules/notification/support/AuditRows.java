package vn.edu.hust.dmhust.modules.notification.support;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.platform.audit.AuditContext;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditQuery;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.audit.AuditSearch;

/** Writes synthetic audit rows as a producer would (record 11 X-5) and returns their ids. */
public final class AuditRows {

  private final AuditRecorder recorder;
  private final AuditQuery query;
  private final TransactionTemplate tx;

  public AuditRows(AuditRecorder recorder, AuditQuery query, TransactionTemplate tx) {
    this.recorder = recorder;
    this.query = query;
    this.tx = tx;
  }

  public UUID write(
      String domain,
      String event,
      String recordType,
      String recordRef,
      Map<String, Object> values,
      UUID corrects) {
    return write(domain, event, recordType, recordRef, values, corrects, null);
  }

  /** As {@link #write}, with the operator's reason. */
  public UUID write(
      String domain,
      String event,
      String recordType,
      String recordRef,
      Map<String, Object> values,
      UUID corrects,
      String reason) {
    UUID actor = UUID.randomUUID();
    AuditEntry entry =
        AuditEntry.byUser(actor, event, recordType, recordRef, Map.of("before", 1), values)
            .withReason(reason)
            .withContext(
                new AuditContext(
                    domain, "SYNTHETIC_ROLE", Instant.parse("2026-12-05T00:00:00Z"), corrects));
    tx.executeWithoutResult(status -> recorder.record(entry));
    return query
        .search(
            new AuditSearch(
                Set.of(domain), recordType, recordRef, event, actor, null, null, null, 0, 1))
        .getContent()
        .get(0)
        .id();
  }

  /** Writes {@code count} entries of one record in one transaction. */
  public void writeMany(
      String domain, String event, String recordType, String recordRef, int count) {
    tx.executeWithoutResult(status -> {
      for (int i = 0; i < count; i++) {
        recorder.record(
            AuditEntry.byUser(
                    UUID.randomUUID(), event, recordType, recordRef, Map.of(), Map.of("n", i))
                .withContext(new AuditContext(domain, "SYNTHETIC_ROLE", null, null)));
      }
    });
  }

  /** The ids of every entry of the record in {@code domains}, in search order (newest first). */
  public List<UUID> ids(Set<String> domains, String recordType, String recordRef) {
    List<UUID> ids = new ArrayList<>();
    for (int page = 0; ; page++) {
      var found =
          query.search(
              new AuditSearch(
                  domains, recordType, recordRef, null, null, null, null, null, page, 100));
      found.getContent().forEach(view -> ids.add(view.id()));
      if (!found.hasNext()) {
        return ids;
      }
    }
  }
}
