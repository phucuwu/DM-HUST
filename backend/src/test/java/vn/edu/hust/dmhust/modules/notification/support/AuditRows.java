package vn.edu.hust.dmhust.modules.notification.support;

import java.time.Instant;
import java.util.Map;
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
    UUID actor = UUID.randomUUID();
    AuditEntry entry =
        AuditEntry.byUser(actor, event, recordType, recordRef, Map.of("before", 1), values)
            .withContext(
                new AuditContext(
                    domain, "SYNTHETIC_ROLE", Instant.parse("2026-12-05T00:00:00Z"), corrects));
    tx.executeWithoutResult(status -> recorder.record(entry));
    return query
        .search(
            new AuditSearch(
                java.util.Set.of(domain),
                recordType,
                recordRef,
                event,
                actor,
                null,
                null,
                null,
                0,
                1))
        .getContent()
        .get(0)
        .id();
  }
}
