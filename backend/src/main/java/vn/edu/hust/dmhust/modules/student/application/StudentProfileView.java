package vn.edu.hust.dmhust.modules.student.application;

import com.fasterxml.jackson.annotation.JsonAnyGetter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.student.domain.ProfileVisibility.Field;
import vn.edu.hust.dmhust.modules.student.domain.ProfileVisibility.Visibility;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.StudentDirectoryStatements.DirectoryRow;
import vn.edu.hust.dmhust.modules.student.infrastructure.persistence.StudentStatements.ProfileRow;

/**
 * A student as one staff caller may see it ({@code StudentProfileView} of
 * contracts/student-api.yaml). Only the fields the caller's roles see are present; a hidden field
 * is absent from the JSON, never null and never masked (AC-S1-F03-005-02). A visible field without
 * a value is present as null.
 */
// TRACE: US-S1-F03-005 AC-S1-F03-005-01 AC-S1-F03-005-02 AC-S1-F03-005-03
public final class StudentProfileView {

  /** The only role that reviews profiles (DEC BQ-29b); the reviewer's identity is never shown. */
  static final String REVIEWER_ROLE = "HOUSING_MANAGER";

  private final Map<String, Object> fields;

  private StudentProfileView(Map<String, Object> fields) {
    this.fields = Collections.unmodifiableMap(fields);
  }

  /** The JSON properties, in contract order. */
  @JsonAnyGetter
  public Map<String, Object> fields() {
    return fields;
  }

  public UUID accountId() {
    return (UUID) fields.get("accountId");
  }

  // TRACE: US-S1-F03-005 AC-S1-F03-005-01 AC-S1-F03-005-02 AC-S1-F03-005-03
  static StudentProfileView of(DirectoryRow row, Visibility visibility) {
    Map<String, Object> all = new LinkedHashMap<>();
    ProfileRow profile = row.profile();
    if (profile != null) {
      all.put(Field.STUDENT_ID.json(), profile.fields().studentId());
      all.put(Field.FULL_NAME.json(), profile.fields().fullName());
    }
    all.put(Field.EMAIL.json(), row.email());
    if (profile != null) {
      all.put(Field.PHONE.json(), profile.fields().phone());
      all.put(Field.FACULTY.json(), profile.fields().faculty());
      all.put(Field.ACADEMIC_PROGRAM.json(), profile.fields().academicProgram());
      all.put(Field.ENROLLMENT_STATUS.json(), profile.fields().enrollmentStatus());
      all.put(Field.GENDER.json(), profile.fields().gender());
      all.put(Field.PROFILE_STATUS.json(), profile.status().name());
      all.put(Field.REJECTION_REASON.json(), profile.rejectionReason());
      all.put(Field.REVIEWED_AT.json(), profile.reviewedAt());
      all.put(Field.REVIEWED_BY_ROLE.json(), profile.reviewedBy() == null ? null : REVIEWER_ROLE);
    }
    all.put(Field.ACCOUNT_STATUS.json(), row.active() ? "ACTIVE" : "INACTIVE");
    if (profile != null) {
      all.put(Field.VERSION.json(), profile.version());
    }
    Map<String, Object> shown = new LinkedHashMap<>();
    shown.put("accountId", row.accountId());
    for (Field field : Field.values()) {
      if (visibility.sees(field) && all.containsKey(field.json())) {
        shown.put(field.json(), all.get(field.json()));
      }
    }
    return new StudentProfileView(shown);
  }
}
