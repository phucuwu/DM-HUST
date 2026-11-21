package vn.edu.hust.dmhust.platform.audit;

/**
 * Who performed an audited action (FND-32). Only {@link #USER} has a DMS account; the other types
 * identify a source without one: a scheduled job, seed data, or the administrator bootstrap.
 */
// TRACE: US-S1-F01-005 AC-S1-F01-005-03
public enum ActorType {
  USER,
  SYSTEM,
  SEED,
  BOOTSTRAP
}
