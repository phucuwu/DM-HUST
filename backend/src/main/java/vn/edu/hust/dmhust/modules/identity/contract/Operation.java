package vn.edu.hust.dmhust.modules.identity.contract;

/**
 * The operations whose permission depends on the role, with their source. Operations not listed are
 * either self-service (a student's own records, decided by ownership) or still without an approved
 * grant ({@code access-control-matrix.md}, "Permissions still outside this reconciliation"); they
 * are added here with their source when a feature implements them.
 */
public enum Operation {
  // access-control-matrix.md, reconciled operation grants: Housing Manager
  ROOM_CREATE,
  ROOM_UPDATE_METADATA,
  ROOM_CHANGE_STATUS,
  ROOM_TYPE_CREATE,
  ROOM_TYPE_EDIT,
  ROOM_TYPE_REVISE_CAPACITY,
  ROOM_TYPE_SCHEDULE_RENT,
  ROOM_TYPE_CHANGE_ACTIVATION,
  ROOM_SCHEDULE_TYPE_REASSIGNMENT,
  // access-control-matrix.md: Accommodation Staff (Sprint 2 workflows)
  ACCOMMODATION_APPLICATION_REVIEW,
  ROOM_ALLOCATE,
  CHECK_IN_RECORD,
  CHECK_OUT_RECORD,
  // 01-ba-decisions.md Q-08 (DEC-10), BQ-06, BQ-12: Housing Manager
  BUILDING_MANAGE,
  // 01-ba-decisions.md §4.2 (Q-13)
  BUILDING_ROOM_DIRECTORY_READ,
  ROOM_TYPE_DETAILS_READ,
  CURRENT_RENT_READ,
  ROOM_RENT_HISTORY_READ,
  ROOM_CAPACITY_HISTORY_READ,
  RENT_HISTORY_READ,
  CAPACITY_HISTORY_READ,
  OCCUPANCY_DASHBOARD_READ,
  ROOM_AUDIT_READ,
  ACCOUNT_AUDIT_READ,
  // 01-ba-decisions.md §4.3: every staff role (Finance and Maintenance see fewer fields)
  STUDENT_SEARCH,
  // DEC BQ-29b: Housing Manager
  STUDENT_PROFILE_REVIEW,
  // DEC BQ-27c: System Administrator
  PASSWORD_RESET,
  // S1-F03 field matrix (approved D-1a; AUTH4 §10.5): every staff role, fields per role
  STUDENT_PROFILE_READ,
  // S1-F03 (AUTH4 §10.5; PR-AUTH-04, PR-AUTH-05; DEC §4.11 P-1): System Administrator only
  STUDENT_PROFILE_CORRECT,
  ACCOUNT_DEACTIVATE,
  ACCOUNT_REACTIVATE,
  CORRECTION_REQUEST_LIST,
  CORRECTION_REQUEST_DECIDE,
  // Sprint 2 catalog change: one change for every Sprint 2 feature (decision L-4,
  // backend/docs/reviews/sprint2/01-approval-record-s2-f05.md). Names are those each feature
  // proposed; grants follow access-control-matrix.md (Sprint 2 update). No endpoint uses them yet.
  // 2.04 (specs/013-s2-applications/contracts/http-api.md): Accommodation Staff
  ACCOMMODATION_INTAKE_MANAGE,
  ACCOMMODATION_APPEAL_REVIEW,
  // 2.05 (specs/014-s2-allocation-residency/lead-handoff.md, P-08): Accommodation Staff
  ROOM_TRANSFER,
  ASSIGNMENT_CANCELLATION_DECIDE,
  ASSIGNMENT_CANCEL,
  RESIDENCY_CORRECT,
  NO_SHOW_LIST_READ,
  CLEARANCE_READ,
  CLEARANCE_REVIEW_RESOLVE,
  ASSIGNMENT_READ,
  // 2.06 and 2.07 (specs/015-s2-metering-billing/contracts/http-api.md, permission catalog
  // handoff): Finance Staff, dormitory-wide
  FINANCE_METER_READ,
  FINANCE_METER_MANAGE,
  FINANCE_READING_READ,
  FINANCE_READING_MANAGE,
  FINANCE_READING_ACCEPT,
  FINANCE_TARIFF_READ,
  FINANCE_TARIFF_MANAGE,
  FINANCE_BILLING_READ,
  FINANCE_BILLING_PREPARE,
  FINANCE_BILLING_ISSUE,
  FINANCE_CHARGE_ADJUST,
  FINANCE_INVOICE_READ,
  // F16 owner collection (specs/016-s2-invoice-payments/plan-gate.md).
  STUDENT_PAYMENT_OWN_READ,
  STUDENT_PAYMENT_OWN_CLAIM,
  FINANCE_PAYMENT_REVIEW,
  FINANCE_PAYMENT_CORRECT,
  FINANCE_PAYMENT_INSTRUCTIONS,
  FINANCE_EVIDENCE_READ,
  FINANCE_EVIDENCE_MANAGE,
  FINANCE_AUDIT_READ,
  // 2.03 (specs/012-s2-account-administration; 06-approval-record-s2-f12.md L-1)
  STAFF_ACCOUNT_CREATE,
  STAFF_ROLE_CHANGE,
  STAFF_DIRECTORY_READ,
  STAFF_BUILDING_ASSIGN,
  // 2.08 (specs/017-s2-notifications-reports): access-control-matrix.md, 2.08 rows (NOT-Q02 to
  // NOT-Q04); names agreed by the lead and the grant confirmed by the PO in
  // 11-approval-record-s2-f17.md L-1. Finance Staff (FINANCE_AUDIT_READ is listed above):
  FINANCE_DEBT_REPORT_READ,
  FINANCE_DEBT_REPORT_EXPORT,
  FINANCE_NOTICE_FAILURE_MANAGE,
  // the same rows and record: Accommodation Staff, within the source process's scope
  ACCOMMODATION_AUDIT_READ,
  ACCOMMODATION_NOTICE_FAILURE_MANAGE
}
