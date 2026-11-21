/**
 * The audit trail (S1-F01 US-S1-F01-005): {@code AuditRecorder} and {@code AuditedOperations} write
 * append-only {@code audit_event} rows; {@code AuditQuery} (S1-F03) reads the SUCCESS rows of one
 * target back for pages such as a student's own change history, without the actor's account id.
 */
package vn.edu.hust.dmhust.platform.audit;
