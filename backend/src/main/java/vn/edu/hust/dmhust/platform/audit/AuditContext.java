package vn.edu.hust.dmhust.platform.audit;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/**
 * Optional business context of an audit entry, for the audit-history review of 2.08 (S2-F17 data
 * model §2): the domain, the role the actor used, the effective time and the entry it corrects. The
 * domain values are plain strings so that the platform imports no business module.
 */
// TRACE: US-S2-F17-008 AC-S2-F17-008-02
public record AuditContext(
    String domain, String actorRole, Instant effectiveAt, UUID correctsEventId) {

  /** The domains of 2.04, 2.05 and 2.06/2.07 audit entries. */
  public static final Set<String> DOMAINS = Set.of("APPLICATION", "RESIDENCY", "FINANCE");

  /** No context, as for every entry written before S2-F17. */
  public static final AuditContext NONE = new AuditContext(null, null, null, null);

  public AuditContext {
    if (domain != null && !DOMAINS.contains(domain)) {
      throw new IllegalArgumentException("Unknown audit domain " + domain);
    }
    if (actorRole != null && (actorRole.isBlank() || actorRole.length() > 40)) {
      throw new IllegalArgumentException("actorRole must be 1 to 40 characters");
    }
  }
}
