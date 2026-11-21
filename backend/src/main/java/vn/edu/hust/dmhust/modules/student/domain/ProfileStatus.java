package vn.edu.hust.dmhust.modules.student.domain;

/** Student profile review states (BQ-29). No profile row means "not submitted". */
// TRACE: US-S1-F02-013 AC-S1-F02-013-03
public enum ProfileStatus {
  PENDING,
  APPROVED,
  REJECTED
}
