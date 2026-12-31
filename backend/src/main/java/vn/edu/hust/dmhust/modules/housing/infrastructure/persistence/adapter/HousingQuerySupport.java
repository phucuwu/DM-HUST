package vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.adapter;

import jakarta.persistence.EntityManager;
import java.util.Objects;
import java.util.Optional;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ReadSlice;
import vn.edu.hust.dmhust.modules.housing.application.port.read.ReadWindow;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.HousingConstraintTranslator;

/** Shared JDBC paging and JPA flush helpers for housing persistence adapters. */
final class HousingQuerySupport {

  /** The current association of each room: the greatest {@code effective_from <= today}. */
  static final String CURRENT_ASSOCIATIONS =
      "SELECT DISTINCT ON (room_id) room_id, room_type_id, capacity_version_id"
          + " FROM room_type_association WHERE effective_from <= :today"
          + " ORDER BY room_id, effective_from DESC";

  static final String CURRENT_RENT =
      "(SELECT p.monthly_rent FROM room_type_rent_price p WHERE p.room_type_id = t.id"
          + " AND p.effective_from <= :today ORDER BY p.effective_from DESC LIMIT 1)";

  private HousingQuerySupport() {}

  static boolean exists(NamedParameterJdbcTemplate jdbc, String sql, MapSqlParameterSource params) {
    Boolean found = jdbc.queryForObject("SELECT EXISTS (" + sql + ")", params, Boolean.class);
    return Boolean.TRUE.equals(found);
  }

  static <T> Optional<T> one(
      NamedParameterJdbcTemplate jdbc,
      String sql,
      MapSqlParameterSource params,
      RowMapper<T> mapper) {
    return jdbc.query(sql, params, mapper).stream().findFirst();
  }

  static <T> ReadSlice<T> page(
      NamedParameterJdbcTemplate jdbc,
      String sql,
      MapSqlParameterSource params,
      ReadWindow page,
      RowMapper<T> mapper) {
    return page(jdbc, sql, "SELECT count(*) FROM (" + sql + ") directory", params, page, mapper);
  }

  static <T> ReadSlice<T> page(
      NamedParameterJdbcTemplate jdbc,
      String sql,
      String countSql,
      MapSqlParameterSource params,
      ReadWindow page,
      RowMapper<T> mapper) {
    long total =
        Objects.requireNonNull(
            jdbc.queryForObject(countSql, params, Long.class), "COUNT(*) must return a row");
    // Only the id sort is exposed by the HTTP contract; no caller string is inserted into SQL.
    String direction = page.descending() ? " DESC" : " ASC";
    var items =
        jdbc.query(
            "SELECT * FROM ("
                + sql
                + ") directory ORDER BY id"
                + direction
                + " LIMIT :limit OFFSET :offset",
            params.addValue("limit", page.size()).addValue("offset", page.offset()),
            mapper);
    return new ReadSlice<>(items, total);
  }

  static void flush(EntityManager entityManager, HousingConstraintTranslator translator) {
    try {
      entityManager.flush();
    } catch (RuntimeException failure) {
      throw translator.translate(failure);
    }
  }

  static void persistAndFlush(
      EntityManager entityManager, HousingConstraintTranslator translator, Object entity) {
    try {
      entityManager.persist(entity);
      entityManager.flush();
    } catch (RuntimeException failure) {
      throw translator.translate(failure);
    }
  }
}
