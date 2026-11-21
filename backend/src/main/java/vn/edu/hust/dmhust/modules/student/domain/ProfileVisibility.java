package vn.edu.hust.dmhust.modules.student.domain;

import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * The field-level authorization matrix of the spec (approved D-1a) and the visibility by profile
 * state (approved D-1e), as a pure function of the caller's roles. Everything not listed is denied.
 * A caller with several roles sees the union of what each role sees (BR-AUTH-49).
 *
 * <ul>
 *   <li>Finance and Maintenance Staff: Student ID, full name, email; APPROVED profiles only.
 *   <li>Accommodation Staff: every profile field and the account status; APPROVED profiles only.
 *   <li>Housing Manager: every profile field, the profile state and rejection reason, the review
 *       time and reviewer role, and the account status; every state.
 *   <li>System Administrator: as the Housing Manager, plus the version (the correction token).
 * </ul>
 */
// TRACE: US-S1-F03-005 AC-S1-F03-005-01 AC-S1-F03-005-02 AC-S1-F03-005-03 AC-S1-F03-005-06
public final class ProfileVisibility {

  /**
   * The fields of {@code StudentProfileView}, in response order; the account id is always shown.
   */
  public enum Field {
    STUDENT_ID("studentId"),
    FULL_NAME("fullName"),
    EMAIL("email"),
    PHONE("phone"),
    FACULTY("faculty"),
    ACADEMIC_PROGRAM("academicProgram"),
    ENROLLMENT_STATUS("enrollmentStatus"),
    GENDER("gender"),
    PROFILE_STATUS("profileStatus"),
    REJECTION_REASON("rejectionReason"),
    REVIEWED_AT("reviewedAt"),
    REVIEWED_BY_ROLE("reviewedByRole"),
    ACCOUNT_STATUS("accountStatus"),
    VERSION("version");

    private final String json;

    Field(String json) {
      this.json = json;
    }

    /** The property name in the API. */
    public String json() {
      return json;
    }
  }

  /** The staff roles that may read student profiles. */
  public enum StaffRole {
    HOUSING_MANAGER,
    ACCOMMODATION_STAFF,
    FINANCE_STAFF,
    MAINTENANCE_STAFF,
    SYSTEM_ADMINISTRATOR
  }

  /** What a caller sees: these fields, of profiles in these states. */
  public record Visibility(Set<Field> fields, Set<ProfileStatus> states) {
    public Visibility {
      fields = fields.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(fields));
      states = states.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(states));
    }

    public boolean sees(Field field) {
      return fields.contains(field);
    }

    public boolean seesState(ProfileStatus state) {
      return states.contains(state);
    }

    /** Whether nothing at all is visible: a caller with no reading role. */
    public boolean isEmpty() {
      return fields.isEmpty();
    }
  }

  private static final Set<Field> MINIMAL =
      EnumSet.of(Field.STUDENT_ID, Field.FULL_NAME, Field.EMAIL);
  private static final Set<Field> PROFILE =
      EnumSet.of(
          Field.STUDENT_ID,
          Field.FULL_NAME,
          Field.EMAIL,
          Field.PHONE,
          Field.FACULTY,
          Field.ACADEMIC_PROGRAM,
          Field.ENROLLMENT_STATUS,
          Field.GENDER);
  private static final Map<StaffRole, Visibility> BY_ROLE = new EnumMap<>(StaffRole.class);

  static {
    Set<Field> accommodation = EnumSet.copyOf(PROFILE);
    accommodation.add(Field.ACCOUNT_STATUS);
    Set<Field> manager = EnumSet.copyOf(accommodation);
    manager.addAll(
        EnumSet.of(
            Field.PROFILE_STATUS,
            Field.REJECTION_REASON,
            Field.REVIEWED_AT,
            Field.REVIEWED_BY_ROLE));
    Set<Field> administrator = EnumSet.copyOf(manager);
    administrator.add(Field.VERSION);
    Set<ProfileStatus> approved = EnumSet.of(ProfileStatus.APPROVED);
    Set<ProfileStatus> every = EnumSet.allOf(ProfileStatus.class);
    BY_ROLE.put(StaffRole.FINANCE_STAFF, new Visibility(MINIMAL, approved));
    BY_ROLE.put(StaffRole.MAINTENANCE_STAFF, new Visibility(MINIMAL, approved));
    BY_ROLE.put(StaffRole.ACCOMMODATION_STAFF, new Visibility(accommodation, approved));
    BY_ROLE.put(StaffRole.HOUSING_MANAGER, new Visibility(manager, every));
    BY_ROLE.put(StaffRole.SYSTEM_ADMINISTRATOR, new Visibility(administrator, every));
  }

  private ProfileVisibility() {}

  /** The union of what {@code roles} see; nothing for no role. */
  // TRACE: US-S1-F03-005 AC-S1-F03-005-01 AC-S1-F03-005-02 AC-S1-F03-005-03 AC-S1-F03-005-06
  public static Visibility forStaff(Collection<StaffRole> roles) {
    Set<Field> fields = EnumSet.noneOf(Field.class);
    Set<ProfileStatus> states = EnumSet.noneOf(ProfileStatus.class);
    for (StaffRole role : roles) {
      fields.addAll(BY_ROLE.get(role).fields());
      states.addAll(BY_ROLE.get(role).states());
    }
    return new Visibility(fields, states);
  }

  /**
   * Whether an account without a submitted profile is visible: only to the roles that see every
   * state (approved D-1e), and then only its account fields.
   */
  public static boolean seesUnsubmitted(Visibility visibility) {
    return visibility.states().containsAll(EnumSet.allOf(ProfileStatus.class));
  }
}
