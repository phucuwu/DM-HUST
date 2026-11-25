package vn.edu.hust.dmhust.modules.identity.contract;

/**
 * The six roles (Auth §1.4; ERD v1 §7), each tied to one classification. The database enforces the
 * same pairing through composite foreign keys.
 */
// TRACE: US-S1-F02-006 AC-S1-F02-006-01
public enum RoleCode {
  STUDENT(Classification.STUDENT),
  HOUSING_MANAGER(Classification.STAFF),
  ACCOMMODATION_STAFF(Classification.STAFF),
  FINANCE_STAFF(Classification.STAFF),
  MAINTENANCE_STAFF(Classification.STAFF),
  SYSTEM_ADMINISTRATOR(Classification.STAFF);

  private final Classification classification;

  RoleCode(Classification classification) {
    this.classification = classification;
  }

  public Classification classification() {
    return classification;
  }

  /** Whether an account of {@code accountClassification} may hold this role. */
  public boolean allowedFor(Classification accountClassification) {
    return classification == accountClassification;
  }
}
