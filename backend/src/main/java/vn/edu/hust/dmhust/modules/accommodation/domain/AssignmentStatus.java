package vn.edu.hust.dmhust.modules.accommodation.domain;

/** The status of a room assignment (ERD v1 §5). */
public enum AssignmentStatus {
  ALLOCATED,
  CHECKED_IN,
  CHECKED_OUT,
  CANCELLED
}
