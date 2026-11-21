package vn.edu.hust.dmhust.modules.housing.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Test principals shaped as S1-F02 authenticates (DEP-1): roles as {@code ROLE_<code>} authorities
 * and the account id as the name. Each has a fixed id and a real {@code user_account} row, because
 * the housing {@code *_by} columns reference it (T024).
 */
public final class HousingPrincipals {

  /** One test caller: a fixed account id and its roles. */
  public record Principal(String label, UUID accountId, List<String> roles) {
    public RequestPostProcessor auth() {
      return user(accountId.toString()).roles(roles.toArray(String[]::new));
    }
  }

  public static final Principal HOUSING_MANAGER =
      of("housingManager", "a0000000-0000-4000-8000-000000000001", "HOUSING_MANAGER");
  public static final Principal SYSTEM_ADMINISTRATOR =
      of("systemAdministrator", "a0000000-0000-4000-8000-000000000002", "SYSTEM_ADMINISTRATOR");
  public static final Principal ACCOMMODATION_STAFF =
      of("accommodationStaff", "a0000000-0000-4000-8000-000000000003", "ACCOMMODATION_STAFF");
  public static final Principal FINANCE_STAFF =
      of("financeStaff", "a0000000-0000-4000-8000-000000000004", "FINANCE_STAFF");
  public static final Principal MAINTENANCE_STAFF =
      of("maintenanceStaff", "a0000000-0000-4000-8000-000000000005", "MAINTENANCE_STAFF");
  public static final Principal STUDENT =
      of("student", "a0000000-0000-4000-8000-000000000006", "STUDENT");
  public static final Principal ADMIN_AND_HOUSING_MANAGER =
      of(
          "adminAndHousingManager",
          "a0000000-0000-4000-8000-000000000007",
          "SYSTEM_ADMINISTRATOR",
          "HOUSING_MANAGER");

  /** Every caller who must get 403 on a housing mutation (research R2). */
  public static final List<Principal> NOT_HOUSING_MANAGERS =
      List.of(SYSTEM_ADMINISTRATOR, ACCOMMODATION_STAFF, FINANCE_STAFF, MAINTENANCE_STAFF, STUDENT);

  private HousingPrincipals() {}

  public static RequestPostProcessor housingManager() {
    return HOUSING_MANAGER.auth();
  }

  private static Principal of(String label, String id, String... roles) {
    return new Principal(label, UUID.fromString(id), List.of(roles));
  }

  /** Inserts the principals' accounts once; repeated calls change nothing. */
  public static void ensureAccounts(JdbcTemplate jdbc) {
    Map<Principal, String> classification = new LinkedHashMap<>();
    for (Principal p :
        List.of(
            HOUSING_MANAGER,
            SYSTEM_ADMINISTRATOR,
            ACCOMMODATION_STAFF,
            FINANCE_STAFF,
            MAINTENANCE_STAFF,
            ADMIN_AND_HOUSING_MANAGER)) {
      classification.put(p, "STAFF");
    }
    classification.put(STUDENT, "STUDENT");
    classification.forEach((p, kind) ->
        jdbc.update(
            "INSERT INTO user_account (id, login_email, classification, full_name,"
                + " password_hash, must_change_password, created_at, updated_at, version)"
                + " VALUES (?, ?, ?, ?, 'fixture-not-a-hash', false, now(), now(), 0)"
                + " ON CONFLICT DO NOTHING",
            p.accountId(),
            p.label() + "-" + p.accountId() + "@example.test",
            kind,
            kind.equals("STAFF") ? "Fixture " + p.label() : null));
  }
}
