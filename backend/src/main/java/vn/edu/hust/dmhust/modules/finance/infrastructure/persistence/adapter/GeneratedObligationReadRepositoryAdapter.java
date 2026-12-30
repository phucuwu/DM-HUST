package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import org.springframework.stereotype.Repository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.GeneratedObligationReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.GeneratedObligationRow;
import vn.edu.hust.dmhust.modules.finance.application.port.read.GeneratedObligationSnapshot;

@Repository
public class GeneratedObligationReadRepositoryAdapter implements GeneratedObligationReadRepository {
  /*
   * One statement, so the committed head and every attribution share one snapshot. No lock.
   *
   * Issued: every line of every original invoice, paid or unpaid and whatever its adjustments, by
   * the line's immutable room, room type and service month; the student comes from the frozen
   * result identity. All months from the first touched month are scanned, so a month after an
   * unbilled gap still blocks.
   *
   * NO_CHARGE (record 29 G-5): the current NO_CHARGE results of the window whose student is in
   * scope or whose retained basis (F15-SOURCE-ADMISSION-v1) has a line of an affected room or room
   * type. A basis in another shape, a basis without lines, or a line whose room or room type is
   * not a UUID cannot show which rooms the result covered. Each such row carries its gap: NO_ROOMS
   * when the basis names no line at all (no lines key, or an empty lines array), which the handler
   * attributes through residency; UNREADABLE when a line, or a basis of another version with lines,
   * cannot be read, which blocks any room or room-type scoped change (fail-closed, as
   * MeterReplacement does). Absent lines never prove room
   * non-membership, and the retained sources object is opaque and names no rooms reliably (as
   * UnissuedUtilityCorrectionTargetReadRepositoryAdapter also holds). PREVIEW results are not
   * obligations and are not read.
   *
   * Indexes (record 31 R-8): the issued lines are found by three branches, one per scope, so each
   * can use its own index: room (PR #187, ix_finance_line_room_kind_month), room type
   * (ix_finance_line_room_type_month) and student (uq_finance_month_result_student_month, then the
   * invoice and line owner indexes). NO_CHARGE results use ix_finance_month_result_no_charge.
   */
  private static final String SQL =
      """
      WITH fence AS (
        SELECT ledger_revision AS committed FROM finance_publication_fence WHERE id=1
      ),
      issued_lines AS (
        SELECT l.id FROM finance_invoice_line l
        WHERE l.room_id=ANY(CAST(:rooms AS uuid[]))
          AND l.service_month>=:from
          AND (CAST(:to AS date) IS NULL OR l.service_month<CAST(:to AS date))
        UNION
        SELECT l.id FROM finance_invoice_line l
        WHERE l.room_type_id=ANY(CAST(:types AS uuid[]))
          AND l.service_month>=:from
          AND (CAST(:to AS date) IS NULL OR l.service_month<CAST(:to AS date))
        UNION
        SELECT l.id FROM finance_month_result r
        JOIN finance_invoice i ON i.month_result_id=r.id
        JOIN finance_invoice_line l ON l.invoice_id=i.id
        WHERE r.student_account_id=ANY(CAST(:students AS uuid[]))
          AND l.service_month>=:from
          AND (CAST(:to AS date) IS NULL OR l.service_month<CAST(:to AS date))
      ),
      issued AS (
        SELECT 'ISSUED'::text AS source,i.id AS invoice_id,r.id AS result_id,
               r.student_account_id,r.billing_month,i.basis_revision,l.room_id,l.room_type_id,
               NULL::text AS gap
        FROM issued_lines x
        JOIN finance_invoice_line l ON l.id=x.id
        JOIN finance_invoice i ON i.id=l.invoice_id
        JOIN finance_month_result r ON r.id=i.month_result_id
      ),
      no_charge_basis AS (
        SELECT m.id AS result_id,m.state,m.student_account_id,m.billing_month,
               m.current_revision_id,v.basis_json,
               CASE WHEN v.basis_json->>'version'='F15-SOURCE-ADMISSION-v1'
                         AND jsonb_typeof(v.basis_json->'lines')='array'
                    THEN jsonb_array_length(v.basis_json->'lines')>0
                    ELSE false END AS known,
               CASE WHEN jsonb_typeof(v.basis_json->'lines')='array'
                    THEN jsonb_array_length(v.basis_json->'lines')=0
                    ELSE v.basis_json->'lines' IS NULL END AS absent
        FROM finance_month_result m
        JOIN finance_month_result_revision v ON v.id=m.current_revision_id
        WHERE m.state='NO_CHARGE'
          AND m.billing_month>=:from
          AND (CAST(:to AS date) IS NULL OR m.billing_month<CAST(:to AS date))
      ),
      no_charge_lines AS (
        SELECT b.result_id,b.state,b.student_account_id,b.billing_month,b.current_revision_id,
               x.room_id,x.room_type_id,COALESCE(x.unknown,false) AS unknown,x.gap
        FROM no_charge_basis b
        LEFT JOIN LATERAL (
          SELECT CASE WHEN y.room_text ~ 'UUID_PATTERN' THEN y.room_text::uuid END AS room_id,
                 CASE WHEN y.type_text ~ 'UUID_PATTERN' THEN y.type_text::uuid END AS room_type_id,
                 NOT (COALESCE(y.room_text ~ 'UUID_PATTERN',false)
                      AND COALESCE(y.type_text ~ 'UUID_PATTERN',false)) AS unknown,
                 CASE WHEN NOT (COALESCE(y.room_text ~ 'UUID_PATTERN',false)
                                AND COALESCE(y.type_text ~ 'UUID_PATTERN',false))
                      THEN 'UNREADABLE' END AS gap
          FROM (
            SELECT CASE WHEN jsonb_typeof(e->'roomId')='string' THEN e->>'roomId' END AS room_text,
                   CASE WHEN jsonb_typeof(e->'roomTypeId')='string' THEN e->>'roomTypeId' END
                     AS type_text
            FROM jsonb_array_elements(
              CASE WHEN b.known THEN b.basis_json->'lines' ELSE '[]'::jsonb END) e
          ) y
          UNION ALL
          SELECT NULL::uuid,NULL::uuid,true,
                 CASE WHEN b.absent THEN 'NO_ROOMS' ELSE 'UNREADABLE' END
          WHERE NOT b.known
        ) x ON true
      ),
      no_charge AS (
        SELECT state::text AS source,NULL::uuid AS invoice_id,result_id,student_account_id,
               billing_month,current_revision_id AS basis_revision,room_id,room_type_id,gap
        FROM no_charge_lines
        WHERE student_account_id=ANY(CAST(:students AS uuid[]))
           OR room_id=ANY(CAST(:rooms AS uuid[]))
           OR room_type_id=ANY(CAST(:types AS uuid[]))
           OR (unknown AND :roomScoped)
      ),
      hits AS (
        SELECT * FROM issued UNION SELECT * FROM no_charge
      )
      SELECT f.committed,h.source,h.invoice_id,h.result_id,h.student_account_id,h.billing_month,
             h.basis_revision,h.room_id,h.room_type_id,h.gap
      FROM fence f LEFT JOIN hits h ON true
      ORDER BY h.billing_month,h.student_account_id,h.source,h.invoice_id,h.result_id,
               h.room_id,h.room_type_id
      """
          .replace(
              "UUID_PATTERN",
              "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

  private final NamedParameterJdbcOperations jdbc;

  public GeneratedObligationReadRepositoryAdapter(NamedParameterJdbcOperations jdbc) {
    this.jdbc = jdbc;
  }

  // TRACE: US-S2-F15-004 AC-S2-F15-004-05 BR-RT-03 BR-RT-15 BR-RT-16 BR-RT-32 BR-RM-55
  @Override
  public GeneratedObligationSnapshot read(
      Set<UUID> roomIds,
      Set<UUID> roomTypeIds,
      Set<UUID> studentIds,
      LocalDate fromMonth,
      Optional<LocalDate> toMonthExclusive) {
    Objects.requireNonNull(fromMonth);
    Objects.requireNonNull(toMonthExclusive);
    if (fromMonth.getDayOfMonth() != 1
        || toMonthExclusive.filter(t -> t.getDayOfMonth() != 1 || !t.isAfter(fromMonth)).isPresent()
        || (roomIds.isEmpty() && roomTypeIds.isEmpty() && studentIds.isEmpty()))
      throw new IllegalArgumentException("Invalid generated-obligation request");
    var p =
        new MapSqlParameterSource("rooms", array(roomIds))
            .addValue("types", array(roomTypeIds))
            .addValue("students", array(studentIds))
            .addValue("roomScoped", !roomIds.isEmpty() || !roomTypeIds.isEmpty())
            .addValue("from", fromMonth)
            .addValue("to", toMonthExclusive.orElse(null), Types.DATE);
    GeneratedObligationSnapshot snapshot =
        jdbc.query(
            SQL,
            p,
            (ResultSetExtractor<GeneratedObligationSnapshot>)
                rs -> {
                  if (!rs.next()) return null;
                  long committed = rs.getLong("committed");
                  var rows = new ArrayList<GeneratedObligationRow>();
                  do {
                    var source = rs.getString("source");
                    if (source == null) continue;
                    rows.add(
                        new GeneratedObligationRow(
                            source,
                            rs.getObject("invoice_id", UUID.class),
                            rs.getObject("result_id", UUID.class),
                            rs.getObject("student_account_id", UUID.class),
                            rs.getDate("billing_month").toLocalDate(),
                            rs.getObject("basis_revision", UUID.class),
                            rs.getObject("room_id", UUID.class),
                            rs.getObject("room_type_id", UUID.class),
                            rs.getString("gap")));
                  } while (rs.next());
                  return new GeneratedObligationSnapshot(committed, rows);
                });
    if (snapshot == null) throw new IllegalStateException("Missing publication fence");
    return snapshot;
  }

  /** A PostgreSQL array literal; UUID text holds only hex digits and hyphens. */
  private static String array(Set<UUID> ids) {
    return ids.stream().map(UUID::toString).sorted().collect(Collectors.joining(",", "{", "}"));
  }
}
