package vn.edu.hust.dmhust.modules.identity.application.credentials;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.housing.application.port.read.StaffScopeRow;
import vn.edu.hust.dmhust.modules.housing.contract.AccommodationScope;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.adapter.StaffScopeReadRepositoryAdapter;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.support.LockWaits;
import vn.edu.hust.dmhust.support.Race;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S2-F12 slice S7: Accommodation Staff building access and the scope contract C-03. */
class StaffBuildingAccessIT extends CredentialsIT {

  @Autowired AccommodationScope scope;
  @Autowired PlatformTransactionManager transactions;

  private HousingFixtures housing;
  private Session actor;
  private UUID buildingA;

  @BeforeEach
  void accommodationStaff() {
    clock.set(Instant.now());
    housing = new HousingFixtures(jdbc);
    actor = sessions.staff("access-actor", RoleCode.ACCOMMODATION_STAFF);
    buildingA = housing.building(3);
    assign(actor.accountId(), buildingA);
  }

  @Test
  @Tag("AC-S2-F12-008-01")
  void theSelectorListsAccommodationStaffWithTheirBuildingsAndRefusesOtherRoles() throws Exception {
    String tag = UUID.randomUUID().toString().substring(0, 8);
    UUID withBuilding = named("Phạm Thị Lan " + tag, RoleCode.ACCOMMODATION_STAFF);
    UUID without = named("Đỗ Văn Minh " + tag, RoleCode.ACCOMMODATION_STAFF);
    named("Finance Person " + tag, RoleCode.FINANCE_STAFF);
    UUID buildingB = housing.building(2);
    assertThat(change(actor, withBuilding, List.of(buildingB), List.of(), REASON).getStatus())
        .isEqualTo(200);
    jdbc.update(
        "UPDATE user_account SET is_active = false, deactivated_at = now() WHERE id = ?", without);

    JsonNode all = data(ok(selector(actor, Map.of("fullName", List.of(tag)))));
    assertThat(names(all)).containsExactlyInAnyOrder("Phạm Thị Lan " + tag, "Đỗ Văn Minh " + tag);
    JsonNode lan = row(all, withBuilding);
    assertThat(lan.get("status").asText()).isEqualTo("ACTIVE");
    assertThat(lan.get("email").asText()).isEqualTo(emailOf(withBuilding));
    assertThat(lan.get("buildings").get(0).get("id").asText()).isEqualTo(buildingB.toString());
    assertThat(lan.has("roles")).isFalse();
    assertThat(row(all, without).get("buildings").size()).isZero();

    assertThat(names(data(ok(selector(actor, Map.of("fullName", List.of("pham thi lan " + tag)))))))
        .containsExactly("Phạm Thị Lan " + tag);
    assertThat(names(data(ok(selector(actor, Map.of("email", List.of(emailOf(without))))))))
        .containsExactly("Đỗ Văn Minh " + tag);
    assertThat(
            names(
                data(
                    ok(
                        selector(
                            actor,
                            Map.of("fullName", List.of(tag), "status", List.of("INACTIVE")))))))
        .containsExactly("Đỗ Văn Minh " + tag);
    assertThat(names(data(ok(selector(actor, Map.of("building", List.of(buildingB.toString())))))))
        .containsExactly("Phạm Thị Lan " + tag);
    assertThat(selector(actor, Map.of("status", List.of("SLEEPING"))).getStatus()).isEqualTo(400);

    Session administrator = sessions.staff("access-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    Session manager = sessions.staff("access-manager", RoleCode.HOUSING_MANAGER);
    assertThat(selector(administrator, Map.of()).getStatus()).isEqualTo(403);
    assertThat(selector(manager, Map.of()).getStatus()).isEqualTo(403);
    assertThat(mvc.perform(get("/api/staff-building-access")).andReturn().getResponse().getStatus())
        .isEqualTo(401);
  }

  @Test
  @Tag("AC-S2-F12-008-01")
  void theSelectorSortsByFullNameInTheRequestedDirection() throws Exception {
    String tag = UUID.randomUUID().toString().substring(0, 8);
    named("An " + tag, RoleCode.ACCOMMODATION_STAFF);
    named("Bình " + tag, RoleCode.ACCOMMODATION_STAFF);
    named("Cường " + tag, RoleCode.ACCOMMODATION_STAFF);

    assertThat(names(data(ok(selector(actor, Map.of("fullName", List.of(tag)))))))
        .containsExactly("An " + tag, "Bình " + tag, "Cường " + tag);
    assertThat(
            names(
                data(
                    ok(
                        selector(
                            actor,
                            Map.of("fullName", List.of(tag), "sort", List.of("fullName,desc")))))))
        .containsExactly("Cường " + tag, "Bình " + tag, "An " + tag);
  }

  @Test
  @Tag("AC-S2-F12-008-02")
  @Tag("AC-S2-F12-008-05")
  @Tag("AC-S2-F12-012-02")
  void aChangeAppliesAtOnceOutsideTheActorsBuildingsKeepsRolesAndSessionsAndIsAudited()
      throws Exception {
    Session target = sessions.staff("access-target", RoleCode.ACCOMMODATION_STAFF);
    UUID buildingB = housing.building(2);
    UUID buildingC = housing.building(2);

    MockHttpServletResponse added =
        change(actor, target.accountId(), List.of(buildingB, buildingC), List.of(), "Cover B, C");

    assertThat(added.getStatus()).as(added.getContentAsString()).isEqualTo(200);
    JsonNode data = data(added);
    assertThat(data.get("changed").asBoolean()).isTrue();
    assertThat(data.get("revision").asLong()).isEqualTo(1);
    assertThat(ids(data.get("buildings"))).containsExactlyInAnyOrder(buildingB, buildingC);
    assertThat(scope.of(target.accountId()).buildings())
        .containsExactlyInAnyOrder(buildingB, buildingC);
    assertThat(scope.of(actor.accountId()).buildings()).containsExactly(buildingA);
    assertThat(roles(target.accountId())).containsExactly("ACCOMMODATION_STAFF");
    assertThat(openSessions(target.accountId())).isEqualTo(1);

    MockHttpServletResponse removed =
        change(actor, target.accountId(), List.of(), List.of(buildingC), "C handed over");
    assertThat(removed.getStatus()).isEqualTo(200);
    assertThat(data(removed).get("revision").asLong()).isEqualTo(2);
    assertThat(scope.of(target.accountId()).buildings()).containsExactly(buildingB);
    assertThat(
            jdbc.queryForObject(
                "SELECT end_reason || ':' || ended_by FROM staff_building_assignment"
                    + " WHERE account_id = ? AND building_id = ?",
                String.class,
                target.accountId(),
                buildingC))
        .isEqualTo("REMOVED:" + actor.accountId());

    List<Map<String, Object>> audits =
        jdbc.queryForList(
            "SELECT actor_account_id AS actor_id, reason, old_values::text AS old, new_values::text AS new"
                + " FROM audit_event WHERE event_type = 'STAFF_BUILDINGS_CHANGED'"
                + " AND target_id = ? ORDER BY (old_values->>'revision')::bigint",
            target.accountId().toString());
    assertThat(audits).hasSize(2);
    assertThat(audits.get(0).get("actor_id")).isEqualTo(actor.accountId());
    assertThat(audits.get(0).get("reason")).isEqualTo("Cover B, C");
    assertThat((String) audits.get(1).get("old"))
        .contains(buildingB.toString(), buildingC.toString());
    assertThat((String) audits.get(1).get("new"))
        .contains(buildingB.toString())
        .doesNotContain(buildingC.toString());
    assertThat(audits.get(1).get("reason")).isEqualTo("C handed over");

    MockHttpServletResponse unchanged =
        change(actor, target.accountId(), List.of(buildingB), List.of(), "Again");
    assertThat(data(unchanged).get("changed").asBoolean()).isFalse();
    assertThat(data(unchanged).get("revision").asLong()).isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F12-008-03")
  void selfChangesAndInvalidRequestsAreRefusedAndChangeNothing() throws Exception {
    UUID target = sessions.staff("refused-target", RoleCode.ACCOMMODATION_STAFF).accountId();
    UUID finance = sessions.staff("refused-finance", RoleCode.FINANCE_STAFF).accountId();
    UUID buildingB = housing.building(2);
    long assignments = count("SELECT count(*) FROM staff_building_assignment");
    long scopes = count("SELECT count(*) FROM staff_scope");

    MockHttpServletResponse self =
        change(actor, actor.accountId(), List.of(buildingB), List.of(), REASON);
    assertThat(self.getStatus()).isEqualTo(403);
    assertThat(error(self).get("code").asText()).isEqualTo("SELF_ASSIGNMENT");
    assertThat(change(actor, target, List.of(buildingB), List.of(), " ").getStatus())
        .isEqualTo(400);
    assertThat(change(actor, target, List.of(buildingB), List.of(), null).getStatus())
        .isEqualTo(400);
    // The operator reason stays 1 to 500 characters (http-api S7) whatever the audit allows.
    MockHttpServletResponse tooLong =
        change(actor, target, List.of(buildingB), List.of(), "x".repeat(501));
    assertThat(tooLong.getStatus()).isEqualTo(400);
    assertThat(tooLong.getContentAsString()).contains("TOO_LONG");
    assertThat(change(actor, target, List.of(), List.of(), REASON).getStatus()).isEqualTo(400);
    assertThat(change(actor, target, List.of(UUID.randomUUID()), List.of(), REASON).getStatus())
        .isEqualTo(400);
    assertThat(change(actor, target, List.of(buildingB), List.of(buildingB), REASON).getStatus())
        .isEqualTo(400);
    MockHttpServletResponse notHolder =
        change(actor, finance, List.of(buildingB), List.of(), REASON);
    assertThat(notHolder.getStatus()).isEqualTo(409);
    assertThat(error(notHolder).get("code").asText()).isEqualTo("NOT_ACCOMMODATION_STAFF");
    assertThat(change(actor, UUID.randomUUID(), List.of(buildingB), List.of(), REASON).getStatus())
        .isEqualTo(404);
    Session administrator = sessions.staff("refused-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    assertThat(change(administrator, target, List.of(buildingB), List.of(), REASON).getStatus())
        .isEqualTo(403);
    assertThat(
            mvc.perform(
                    put("/api/staff-building-access/" + target)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"add\":[],\"remove\":[],\"reason\":\"x\"}"))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(401);

    assertThat(count("SELECT count(*) FROM staff_building_assignment")).isEqualTo(assignments);
    assertThat(count("SELECT count(*) FROM staff_scope")).isEqualTo(scopes);
  }

  @Test
  @Tag("AC-S2-F12-008-04")
  void theNextReadAfterCommitNoLongerHoldsARemovedBuildingAndTheRevisionMoves() throws Exception {
    Session target = sessions.staff("next-request", RoleCode.ACCOMMODATION_STAFF);
    UUID buildingB = housing.building(2);
    change(actor, target.accountId(), List.of(buildingB), List.of(), REASON);
    AccommodationScope.Scope before = scope.of(target.accountId());
    assertThat(before.includes(buildingB)).isTrue();

    change(actor, target.accountId(), List.of(), List.of(buildingB), "Removed from B");

    AccommodationScope.Scope after = scope.of(target.accountId());
    assertThat(after.includes(buildingB)).isFalse();
    assertThat(after.revision()).isGreaterThan(before.revision());
    assertThat(openSessions(target.accountId())).isEqualTo(1);
    assertThat(
            mvc.perform(get("/api/me").cookie(target.cookie()))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(200);
  }

  @Test
  @Tag("AC-S2-F12-008-04")
  void theLockedScopeReadHoldsOffABuildingChangeUntilItsTransactionEnds() throws Exception {
    UUID target = sessions.staff("locked-read", RoleCode.ACCOMMODATION_STAFF).accountId();
    UUID buildingB = housing.building(2);
    change(actor, target, List.of(buildingB), List.of(), REASON);
    TransactionTemplate tx = new TransactionTemplate(transactions);
    assertThatThrownBy(() -> scope.lockedOf(target))
        .isInstanceOf(IllegalTransactionStateException.class);

    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch locked = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    try {
      Future<AccommodationScope.Scope> reader =
          pool.submit(() ->
              tx.execute(status -> {
                AccommodationScope.Scope held = scope.lockedOf(target);
                locked.countDown();
                await(release);
                return held;
              }));
      assertThat(locked.await(5, TimeUnit.SECONDS)).isTrue();
      Future<MockHttpServletResponse> removal =
          pool.submit(() -> change(actor, target, List.of(), List.of(buildingB), REASON));
      LockWaits.awaitWaiters(jdbc, 1);
      assertThat(removal.isDone()).isFalse();
      release.countDown();

      assertThat(reader.get(5, TimeUnit.SECONDS).includes(buildingB)).isTrue();
      assertThat(removal.get(5, TimeUnit.SECONDS).getStatus()).isEqualTo(200);
      assertThat(scope.of(target).includes(buildingB)).isFalse();
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S2-F12-008-04")
  void aFirstAssignmentCommittedDuringTheLockedReadIsReturnedWithItsScopeRowLocked()
      throws Exception {
    UUID target = sessions.staff("first-assignment", RoleCode.ACCOMMODATION_STAFF).accountId();
    UUID buildingB = housing.building(2);
    ExecutorService other = Executors.newSingleThreadExecutor();
    AtomicInteger tries = new AtomicInteger();
    // The first lock finds no row; the first assignment then commits before the scope is read.
    NamedParameterJdbcTemplate interleaved =
        new NamedParameterJdbcTemplate(jdbc) {
          @Override
          public <T> List<T> queryForList(String sql, SqlParameterSource params, Class<T> type) {
            List<T> rows = super.queryForList(sql, params, type);
            if (tries.getAndIncrement() == 0) {
              assertThat(rows).isEmpty();
              MockHttpServletResponse added =
                  call(() ->
                      other
                          .submit(
                              () -> change(actor, target, List.of(buildingB), List.of(), REASON))
                          .get(10, TimeUnit.SECONDS));
              assertThat(added.getStatus()).isEqualTo(200);
            }
            return rows;
          }
        };
    try {
      new TransactionTemplate(transactions)
          .executeWithoutResult(status -> {
            StaffScopeRow held =
                new StaffScopeReadRepositoryAdapter(interleaved).lockedScopeOf(target);
            assertThat(held.buildings()).containsExactly(buildingB);
            assertThat(held.revision()).isEqualTo(1);
            assertThat(tries).hasValue(2);
            Future<?> writer =
                other.submit(() ->
                    jdbc.queryForList(
                        "SELECT account_id FROM staff_scope WHERE account_id = ?"
                            + " FOR UPDATE NOWAIT",
                        target));
            assertThatThrownBy(() -> writer.get(10, TimeUnit.SECONDS))
                .hasCauseInstanceOf(PessimisticLockingFailureException.class);
          });
    } finally {
      other.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S2-F12-008-04")
  void buildingsWithoutAScopeRowFailTheLockedReadUntilTheNextBuildingChangeCreatesIt()
      throws Exception {
    UUID target = sessions.staff("no-scope-row", RoleCode.ACCOMMODATION_STAFF).accountId();
    UUID buildingB = housing.building(2);
    assign(target, buildingB);
    // Only data written outside the application looks like this.
    jdbc.update("DELETE FROM staff_scope WHERE account_id = ?", target);
    TransactionTemplate tx = new TransactionTemplate(transactions);

    assertThatThrownBy(() -> tx.execute(status -> scope.lockedOf(target)))
        .hasStackTraceContaining("no staff_scope row to lock");
    assertThat(scope.of(target).buildings()).containsExactly(buildingB);

    // Adding the building the member already has creates the missing row and changes nothing else.
    MockHttpServletResponse repeated =
        change(actor, target, List.of(buildingB), List.of(), "Create the scope row");
    assertThat(data(ok(repeated)).get("changed").asBoolean()).isFalse();
    AccommodationScope.Scope held = tx.execute(status -> scope.lockedOf(target));
    assertThat(held.buildings()).containsExactly(buildingB);
  }

  @Test
  @Tag("AC-S2-F12-008-06")
  @Tag("AC-S2-F12-012-02")
  void twoConcurrentChangesToOneTargetLoseNothingAndAuditTheStateEachReplaced() throws Exception {
    Session second = sessions.staff("access-second", RoleCode.ACCOMMODATION_STAFF);
    for (int run = 0; run < 5; run++) {
      UUID target = sessions.staff("race-target", RoleCode.ACCOMMODATION_STAFF).accountId();
      UUID buildingX = housing.building(2);
      UUID buildingY = housing.building(2);
      // The scope row exists already, so only its FOR UPDATE lock, not the insert of a new row,
      // can serialize the two changes.
      jdbc.update("INSERT INTO staff_scope (account_id) VALUES (?)", target);
      AtomicReference<MockHttpServletResponse> a = new AtomicReference<>();
      AtomicReference<MockHttpServletResponse> b = new AtomicReference<>();

      Race.run(
          () -> a.set(call(() -> change(actor, target, List.of(buildingX), List.of(), "Add X"))),
          () -> b.set(call(() -> change(second, target, List.of(buildingY), List.of(), "Add Y"))));

      assertThat(List.of(a.get().getStatus(), b.get().getStatus()))
          .as("run %d", run)
          .containsExactly(200, 200);
      assertThat(scope.of(target).buildings())
          .as("run %d", run)
          .containsExactlyInAnyOrder(buildingX, buildingY);
      assertThat(scope.of(target).revision()).as("run %d", run).isEqualTo(2);
      List<Map<String, Object>> audits =
          jdbc.queryForList(
              "SELECT old_values->'buildings' AS old, new_values->'buildings' AS new,"
                  + " (old_values->>'revision')::bigint AS rev"
                  + " FROM audit_event WHERE event_type = 'STAFF_BUILDINGS_CHANGED'"
                  + " AND target_id = ? ORDER BY rev",
              target.toString());
      assertThat(audits).as("run %d", run).hasSize(2);
      assertThat(String.valueOf(audits.get(0).get("old"))).isEqualTo("[]");
      assertThat(String.valueOf(audits.get(1).get("old")))
          .as("the second change replaced the first one's result")
          .isEqualTo(String.valueOf(audits.get(0).get("new")));
    }
  }

  @Test
  @Tag("AC-S2-F12-008-07")
  void removingTheRoleEndsTheAssignmentsAndARegrantedRoleStartsWithNoBuilding() throws Exception {
    Session admin = sessions.staff("role-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    UUID target = sessions.staff("role-loser", RoleCode.ACCOMMODATION_STAFF).accountId();
    UUID buildingB = housing.building(2);
    change(actor, target, List.of(buildingB), List.of(), REASON);
    long revision = scope.of(target).revision();

    assertThat(changeRoles(admin, target, List.of("FINANCE_STAFF"), "Moved to finance").getStatus())
        .isEqualTo(200);

    AccommodationScope.Scope removed = scope.of(target);
    assertThat(removed.buildings()).isEmpty();
    assertThat(removed.revision()).isGreaterThan(revision);
    assertThat(
            jdbc.queryForObject(
                "SELECT end_reason || ':' || ended_by FROM staff_building_assignment"
                    + " WHERE account_id = ? AND building_id = ?",
                String.class,
                target,
                buildingB))
        .isEqualTo("ROLE_REMOVED:" + admin.accountId());
    assertThat(
            jdbc.queryForObject(
                "SELECT reason FROM audit_event WHERE event_type = 'STAFF_BUILDINGS_ENDED'"
                    + " AND target_id = ?",
                String.class,
                target.toString()))
        .isEqualTo("Moved to finance");

    assertThat(
            changeRoles(admin, target, List.of("ACCOMMODATION_STAFF"), "Back to accommodation")
                .getStatus())
        .isEqualTo(200);
    assertThat(scope.of(target).buildings()).isEmpty();
    assertThat(change(actor, target, List.of(buildingB), List.of(), REASON).getStatus())
        .isEqualTo(200);
    assertThat(scope.of(target).buildings()).containsExactly(buildingB);
    assertThat(
            count(
                "SELECT count(*) FROM staff_building_assignment WHERE account_id = '"
                    + target
                    + "'"))
        .isEqualTo(2);
  }

  private void assign(UUID account, UUID building) {
    jdbc.update("INSERT INTO staff_scope (account_id) VALUES (?) ON CONFLICT DO NOTHING", account);
    jdbc.update(
        "INSERT INTO staff_building_assignment (id, account_id, building_id, assigned_at,"
            + " assigned_by) VALUES (?, ?, ?, now(), ?)",
        UUID.randomUUID(),
        account,
        building,
        account);
  }

  private UUID named(String fullName, RoleCode role) {
    UUID id = sessions.staff("selector", role).accountId();
    jdbc.update("UPDATE user_account SET full_name = ? WHERE id = ?", fullName, id);
    return id;
  }

  private MockHttpServletResponse change(
      Session as, UUID target, List<UUID> add, List<UUID> remove, String reason) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("add", add);
    body.put("remove", remove);
    body.put("reason", reason);
    return mvc.perform(
            put("/api/staff-building-access/" + target)
                .with(csrf())
                .cookie(as.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
        .andReturn()
        .getResponse();
  }

  private MockHttpServletResponse changeRoles(
      Session as, UUID target, List<String> roles, String reason) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("roles", roles);
    body.put("reason", reason);
    return mvc.perform(
            put("/api/staff-accounts/" + target + "/roles")
                .with(csrf())
                .cookie(as.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
        .andReturn()
        .getResponse();
  }

  private MockHttpServletResponse selector(Session as, Map<String, List<String>> params)
      throws Exception {
    MockHttpServletRequestBuilder request = get("/api/staff-building-access").cookie(as.cookie());
    params.forEach((name, values) -> values.forEach(value -> request.param(name, value)));
    return mvc.perform(request).andReturn().getResponse();
  }

  private MockHttpServletResponse ok(MockHttpServletResponse response) throws Exception {
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    return response;
  }

  private static List<String> names(JsonNode page) {
    List<String> names = new ArrayList<>();
    page.get("items").forEach(item -> names.add(item.get("fullName").asText()));
    return names;
  }

  private static JsonNode row(JsonNode page, UUID account) {
    for (JsonNode item : page.get("items")) {
      if (item.get("accountId").asText().equals(account.toString())) {
        return item;
      }
    }
    throw new AssertionError("no row for " + account);
  }

  private static Set<UUID> ids(JsonNode buildings) {
    Set<UUID> ids = new java.util.HashSet<>();
    buildings.forEach(b -> ids.add(UUID.fromString(b.get("id").asText())));
    return ids;
  }

  private List<String> roles(UUID account) {
    return jdbc.queryForList(
        "SELECT role_code FROM account_role WHERE account_id = ? ORDER BY role_code",
        String.class,
        account);
  }

  private long openSessions(UUID account) {
    return count(
        "SELECT count(*) FROM dms_session WHERE account_id = '"
            + account
            + "' AND revoked_at IS NULL");
  }

  private long count(String sql) {
    return jdbc.queryForObject(sql, Long.class);
  }

  private static void await(CountDownLatch latch) {
    try {
      latch.await(5, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  private static <T> T call(java.util.concurrent.Callable<T> request) {
    try {
      return request.call();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }
}
