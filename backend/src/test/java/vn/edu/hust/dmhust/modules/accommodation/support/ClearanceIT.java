package vn.edu.hust.dmhust.modules.accommodation.support;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ClearanceJobs;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ManageClearanceHandler;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;

/** Base of the S5 tests: real departures, with {@link FinancialReadinessDouble} for Finance. */
@Import(FinancialReadinessDouble.Config.class)
public abstract class ClearanceIT extends ResidencyIT {

  @Autowired protected FinancialReadinessDouble finance;
  @Autowired protected ManageClearanceHandler clearances;
  @Autowired private SingleRunJobs singleRun;

  /** The jobs, called by the tests; the application's own are off by default. */
  protected ClearanceJobs jobs;

  @BeforeEach
  void clearanceSetUp() {
    finance.reset();
    jobs = new ClearanceJobs(clearances, singleRun);
    jdbc.update("DELETE FROM finance_feed_checkpoint");
    jdbc.update("DELETE FROM clearance_review_item");
    jdbc.update("DELETE FROM clearance");
  }

  /** The assignment of a resident of {@code roomId} who has just left. */
  protected UUID departed(UUID roomId) {
    UUID id = resident(roomId);
    checkOut(id, null);
    return id;
  }

  /** A departed resident whose clearance is FINAL. */
  protected UUID cleared(UUID roomId) {
    UUID id = departed(roomId);
    finance.answer(studentOf(id));
    clearances.evaluate(studentOf(id));
    return id;
  }

  /** The latest clearance of the assignment's stay. */
  protected Map<String, Object> clearanceOf(UUID assignment) {
    return jdbc.queryForMap(
        "SELECT c.*, c.blocking_categories::text AS blocks FROM clearance c WHERE c.stay_id = ?"
            + " ORDER BY c.created_at DESC, c.status LIMIT 1",
        row(assignment).get("stay_id"));
  }

  protected UUID clearanceId(UUID assignment) {
    return (UUID) clearanceOf(assignment).get("id");
  }

  protected List<Map<String, Object>> itemsOf(UUID assignment) {
    return jdbc.queryForList(
        "SELECT i.*, i.blocking_categories::text AS blocks FROM clearance_review_item i"
            + " WHERE i.clearance_id = ? ORDER BY i.raised_at, i.id",
        clearanceId(assignment));
  }

  protected long position() {
    return jdbc.queryForObject(
        "SELECT COALESCE(max(position), 0) FROM finance_feed_checkpoint", Long.class);
  }
}
