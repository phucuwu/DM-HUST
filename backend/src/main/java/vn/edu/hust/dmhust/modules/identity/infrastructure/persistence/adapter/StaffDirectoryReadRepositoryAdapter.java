package vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.adapter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.identity.application.port.read.StaffDirectoryQuery;
import vn.edu.hust.dmhust.modules.identity.application.port.read.StaffDirectoryReadRepository;
import vn.edu.hust.dmhust.modules.identity.application.port.read.StaffDirectoryRow;
import vn.edu.hust.dmhust.modules.identity.domain.NameFolding;

/** JDBC adapter for the staff directory (S2-F12 slice S6). */
// TRACE: US-S2-F12-007 AC-S2-F12-007-01 AC-S2-F12-007-02 US-S2-F12-008 AC-S2-F12-008-01
@Repository
public class StaffDirectoryReadRepositoryAdapter implements StaffDirectoryReadRepository {

  private final NamedParameterJdbcOperations jdbc;

  public StaffDirectoryReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public List<StaffDirectoryRow> find(StaffDirectoryQuery query) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    String where = where(query, params);
    params.addValue("limit", query.size()).addValue("offset", (long) query.page() * query.size());
    return jdbc.query(
        "SELECT a.id, a.full_name, a.login_email, a.is_active,"
            + " (SELECT string_agg(r.role_code, ',' ORDER BY r.role_code) FROM account_role r"
            + " WHERE r.account_id = a.id) AS roles"
            + " FROM user_account a WHERE "
            + where
            + (query.descending()
                ? " ORDER BY a.full_name_search DESC, a.id DESC"
                : " ORDER BY a.full_name_search, a.id")
            + " LIMIT :limit OFFSET :offset",
        params,
        (rs, i) -> {
          String roles = rs.getString("roles");
          return new StaffDirectoryRow(
              rs.getObject("id", UUID.class),
              rs.getString("full_name"),
              rs.getString("login_email"),
              rs.getBoolean("is_active"),
              roles == null ? List.of() : Arrays.asList(roles.split(",")));
        });
  }

  // TRACE: US-S2-F12-007 AC-S2-F12-007-01 AC-S2-F12-007-02
  @Override
  public long count(StaffDirectoryQuery query) {
    MapSqlParameterSource params = new MapSqlParameterSource();
    Long n =
        jdbc.queryForObject(
            "SELECT count(*) FROM user_account a WHERE " + where(query, params),
            params,
            Long.class);
    return n == null ? 0 : n;
  }

  @Override
  public boolean holdsRole(UUID accountId, String role) {
    Boolean held =
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM account_role WHERE account_id = :id AND role_code = :role)",
            new MapSqlParameterSource().addValue("id", accountId).addValue("role", role),
            Boolean.class);
    return Boolean.TRUE.equals(held);
  }

  /** Staff only; each given filter narrows (AND); values inside one filter widen (OR). */
  private static String where(StaffDirectoryQuery query, MapSqlParameterSource params) {
    List<String> clauses = new ArrayList<>();
    clauses.add("a.classification = 'STAFF'");
    if (query.fullNameFolded() != null && !query.fullNameFolded().isBlank()) {
      clauses.add("a.full_name_search LIKE :name ESCAPE '!'");
      params.addValue("name", "%" + escape(query.fullNameFolded()) + "%");
    }
    if (query.emailFolded() != null && !query.emailFolded().isBlank()) {
      // NameFolding.FROM contains only non-ASCII letters. In UTF-8, equal byte and character
      // lengths prove the lowercased address is ASCII. Other encodings need the full fold.
      clauses.add(
          "CASE WHEN current_setting('server_encoding') = 'UTF8'"
              + " AND octet_length(lower(a.login_email)) = char_length(lower(a.login_email))"
              + " THEN lower(a.login_email)"
              + " ELSE translate(lower(a.login_email), :foldFrom, :foldTo) END LIKE :email ESCAPE '!'");
      params.addValue("foldFrom", NameFolding.FROM);
      params.addValue("foldTo", NameFolding.TO);
      params.addValue("email", "%" + escape(query.emailFolded()) + "%");
    }
    if (!query.roles().isEmpty()) {
      clauses.add(
          "EXISTS (SELECT 1 FROM account_role r WHERE r.account_id = a.id"
              + " AND r.role_code IN (:roles))");
      params.addValue("roles", query.roles());
    }
    if (!query.active().isEmpty()) {
      clauses.add("a.is_active IN (:active)");
      params.addValue("active", query.active());
    }
    if (query.within() != null) {
      if (query.within().isEmpty()) {
        clauses.add("FALSE");
      } else {
        clauses.add("a.id IN (:within)");
        params.addValue("within", query.within());
      }
    }
    return String.join(" AND ", clauses);
  }

  private static String escape(String text) {
    // '!' is the LIKE escape character: it and the two wildcards match literally.
    return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
  }
}
