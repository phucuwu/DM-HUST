package vn.edu.hust.dmhust.modules.application.domain;

/** The status of an application (data-model.md, table {@code application}). */
public enum ApplicationStatus {
  SUBMITTED,
  UNDER_REVIEW,
  APPROVED,
  REJECTED,
  WITHDRAWN
}
