package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import jakarta.servlet.http.Cookie;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.CheckInResult;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.CheckoutResult;
import vn.edu.hust.dmhust.modules.accommodation.application.residency.TransferResult;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.finance.application.billing.ManageMonthlyChargeAdmissionHandler;
import vn.edu.hust.dmhust.modules.finance.application.billing.MonthlyChargeAdmission;
import vn.edu.hust.dmhust.modules.finance.application.billing.ReadMonthlyRentHandler;
import vn.edu.hust.dmhust.modules.finance.contract.EffectiveHousingFactsPort;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsPort;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.MonthResultWriteRepository;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.LockWaits;
import vn.edu.hust.dmhust.support.Race;
import vn.edu.hust.dmhust.support.TestSessions;

/**
 * The billing-batch routes end to end on PostgreSQL: residency made by D's real allocation,
 * check-in, checkout and correction (C-09), rent from housing's real rows (FC-6), real cookie
 * sessions and CSRF, and the production preparer and issuer.
 *
 * <p>Production admission reports utility unavailable for every room with a billed night (no
 * reviewed producer lists a room's residents yet). Cases that need a complete charge therefore use
 * rooms the test declares <b>without metered utility</b> ({@link UnmeteredRooms}): a labelled
 * fixture, the same substitute MonthlyChargeAdmissionIT uses, and the only one. Every other room
 * gets the production answer. Rent: 3,100,000 VND a month, so a March night costs 100,000.
 */
@Import(FinanceBillingBatchHttpIT.Unmetered.class)
class FinanceBillingBatchHttpIT extends ResidencyIT {
  private static final String PATH = "/api/finance/billing-batches";
  private static final String CSRF = "f15-batch-csrf-token";
  private static final LocalDate MARCH = LocalDate.of(2027, 3, 1);
  private static final LocalDate APR_1 = LocalDate.of(2027, 4, 1);
  private static final String DUE = "2027-04-30";

  /** Rooms the test declares without metered utility; the admission bills them rent only. */
  public static final class UnmeteredRooms {
    private final Set<UUID> rooms = ConcurrentHashMap.newKeySet();

    void add(UUID room) {
      rooms.add(room);
    }

    boolean contains(UUID room) {
      return rooms.contains(room);
    }
  }

  @TestConfiguration(proxyBeanMethods = false)
  static class Unmetered {
    @Bean
    UnmeteredRooms unmeteredRooms() {
      return new UnmeteredRooms();
    }

    @Bean
    @Primary
    MonthlyChargeAdmission unmeteredRoomAdmission(
        Clock clock,
        FinanceBillingGuard guards,
        ResidencyFactsPort residency,
        EffectiveHousingFactsPort housing,
        ObjectMapper json,
        UnmeteredRooms rooms) {
      return new ManageMonthlyChargeAdmissionHandler(
          clock,
          guards,
          new ReadMonthlyRentHandler(residency, housing),
          housing,
          (student, month, room, type, nights, utility, at) ->
              rooms.contains(room)
                  ? new ManageMonthlyChargeAdmissionHandler.Share(List.of(), null, Set.of())
                  : ManageMonthlyChargeAdmissionHandler.FULL_ROOM_ROSTER_UNAVAILABLE.share(
                      student, month, room, type, nights, utility, at),
          json);
    }
  }

  private record Reply(int status, JsonNode body) {
    JsonNode data() {
      return body.get("data");
    }

    String code() {
      return body.get("error").get("code").asText();
    }
  }

  @Autowired private UnmeteredRooms unmetered;
  @Autowired private MonthResultWriteRepository resultWrites;
  @Autowired private ManageSessionHandler signIn;
  @Autowired private DmsJwtCodec codec;

  private TestSessions sessions;
  private HousingFixtures.Type twinType;

  @BeforeEach
  void billingRooms() {
    sessions = new TestSessions(jdbc, signIn, codec);
    twinType =
        fixtures.housing().roomType(HousingFixtures.unique("Twin"), 2, 3_100_000L, "ACTIVE", SINCE);
  }

  private UUID twin(boolean metered) {
    UUID id = fixtures.housing().room(building, "3", twinType, SINCE);
    if (!metered) unmetered.add(id);
    return id;
  }

  /** A Finance actor signed in at the current clock. */
  private TestSessions.Session finance() {
    return sessions.staff("f15-batch", RoleCode.FINANCE_STAFF);
  }

  private Reply send(MockHttpServletRequestBuilder request, TestSessions.Session actor)
      throws Exception {
    if (actor != null) request.cookie(actor.cookie());
    var response = mvc.perform(request).andReturn().getResponse();
    var text = response.getContentAsString();
    return new Reply(response.getStatus(), text.isEmpty() ? null : json.readTree(text));
  }

  private Reply post(String path, TestSessions.Session actor, Object body) throws Exception {
    return send(
        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path)
            .contentType("application/json")
            .content(json.writeValueAsString(body))
            .cookie(new Cookie("XSRF-TOKEN", CSRF))
            .header("X-XSRF-TOKEN", CSRF),
        actor);
  }

  private Reply read(UUID batch, TestSessions.Session actor) throws Exception {
    return send(get(PATH + "/" + batch), actor);
  }

  private static Map<String, Object> create(UUID request, LocalDate month, List<UUID> students) {
    var body = new LinkedHashMap<String, Object>();
    body.put("billingMonth", month.toString());
    body.put("studentAccountIds", students.stream().map(UUID::toString).toList());
    body.put("requestId", request.toString());
    return body;
  }

  private Reply prepare(TestSessions.Session actor, UUID request, List<UUID> students)
      throws Exception {
    return post(PATH, actor, create(request, MARCH, students));
  }

  private Reply prepared(TestSessions.Session actor, List<UUID> students) throws Exception {
    var reply = prepare(actor, UUID.randomUUID(), students);
    assertThat(reply.status()).as(reply.body().toString()).isEqualTo(201);
    return reply;
  }

  private static Map<String, Object> issueBody(UUID request, String revision, String due) {
    var body = new LinkedHashMap<String, Object>();
    body.put("expectedRevision", revision);
    body.put("dueDate", due);
    body.put("requestId", request.toString());
    return body;
  }

  private Reply issue(TestSessions.Session actor, JsonNode batch, UUID request, String due)
      throws Exception {
    return post(
        PATH + "/" + batch.get("id").asText() + "/issue",
        actor,
        issueBody(request, batch.get("revision").asText(), due));
  }

  /**
   * One assignment per room, allocated now and then checked in on 1 February; the clock then stands
   * at the arrival. Allocation happens before the clock moves past the intake.
   */
  private List<UUID> live(UUID... rooms) {
    var ids = new ArrayList<UUID>();
    for (var room : rooms) ids.add(allocated(room));
    clock.set(ARRIVAL);
    for (var id : ids) checkIn(id, null);
    return ids;
  }

  /** Students of {@code count} residents of {@code room}; the clock then stands at 2 April. */
  private List<UUID> residents(UUID room, int count) {
    var rooms = new UUID[count];
    java.util.Arrays.fill(rooms, room);
    var students = live(rooms).stream().map(this::studentOf).toList();
    clock.set(hanoi(APR_1.plusDays(1), 9));
    return students;
  }

  /**
   * The publication fence is shared by every test on this database and never goes back, so what
   * this test issues can be stamped later than its own clock. Moves the clock up to the fence.
   */
  private void notBeforeTheLastPublication() {
    var fence =
        jdbc.queryForObject(
            "SELECT last_posted_at FROM finance_publication_fence WHERE id=1",
            java.sql.Timestamp.class);
    if (fence != null && fence.toInstant().isAfter(clock.instant())) clock.set(fence.toInstant());
  }

  private static Set<String> ids(JsonNode array) {
    var values = new HashSet<String>();
    for (var value : array) values.add(value.asText());
    return values;
  }

  private long number(String sql, Object... args) {
    return jdbc.queryForObject(sql, Long.class, args);
  }

  private long invoices(List<UUID> students) {
    return number(
        "SELECT count(*) FROM finance_invoice i JOIN finance_month_result r ON r.id=i.month_result_id"
            + " WHERE r.student_account_id = ANY(?::uuid[])",
        array(students));
  }

  private static String array(List<UUID> ids) {
    return ids.stream()
        .map(UUID::toString)
        .reduce((a, b) -> a + "," + b)
        .map(s -> "{" + s + "}")
        .orElse("{}");
  }

  /** Every Finance effect for these students: results, revisions, invoices, ledger and outcomes. */
  private Map<String, Long> effects(List<UUID> students) {
    var a = array(students);
    var counts = new LinkedHashMap<String, Long>();
    counts.put(
        "revisions",
        number(
            "SELECT count(*) FROM finance_month_result_revision v JOIN finance_month_result r"
                + " ON r.id=v.result_id WHERE r.student_account_id = ANY(?::uuid[])",
            a));
    counts.put("invoices", invoices(students));
    counts.put(
        "issued",
        number(
            "SELECT count(*) FROM finance_month_result WHERE state<>'PREVIEW'"
                + " AND student_account_id = ANY(?::uuid[])",
            a));
    counts.put(
        "outcomes", number("SELECT count(*) FROM finance_outcome WHERE owner = ANY(?::uuid[])", a));
    counts.put(
        "ledger", number("SELECT ledger_revision FROM finance_publication_fence WHERE id=1"));
    return counts;
  }

  private static Set<String> names(JsonNode node) {
    return new HashSet<>(node.propertyNames());
  }

  @Test
  @Tag("AC-S2-F15-006-03")
  @Tag("BR-RT-03")
  @Tag("BR-RM-55")
  @Tag("AC-S2-F15-001-02")
  void aReadyBatchIsPreparedReadByAnyFinanceActorAndIssuedAsOneOriginalInvoicePerStudentMonth()
      throws Exception {
    var students = residents(twin(false), 2);
    var preparer = finance();

    var batch = prepared(preparer, students).data();
    assertThat(names(batch))
        .containsExactlyInAnyOrder(
            "id", "billingMonth", "revision", "preparedAt", "stale", "ready", "cases");
    assertThat(batch.get("billingMonth").asText()).isEqualTo("2027-03-01");
    assertThat(batch.get("stale").asBoolean()).isFalse();
    assertThat(batch.get("ready").asBoolean()).isTrue();
    assertThat(batch.get("cases")).hasSize(2);
    for (var c : batch.get("cases")) {
      assertThat(names(c))
          .containsExactlyInAnyOrder(
              "studentAccountId", "state", "complete", "lines", "totalVnd", "reasons");
      assertThat(c.get("state").asText()).isEqualTo("PREVIEW");
      assertThat(c.get("complete").asBoolean()).isTrue();
      assertThat(c.get("totalVnd").asText()).isEqualTo("3100000");
      assertThat(c.get("reasons")).isEmpty();
      var line = c.get("lines").get(0);
      assertThat(c.get("lines")).hasSize(1);
      assertThat(line.get("kind").asText()).isEqualTo("RENT");
      assertThat(line.get("amountVnd").asText()).isEqualTo("3100000");
      var calc = line.get("calculation");
      assertThat(calc.get("unit").asText()).isEqualTo("resident-night");
      assertThat(calc.get("residentBillableNights").asInt()).isEqualTo(31);
      assertThat(calc.get("actualMonthDays").asInt()).isEqualTo(31);
      assertThat(calc.get("roomBillableNights").isNull()).isTrue();
      assertThat(line.get("sourceReferences")).isNotEmpty();
    }

    // B-3: another active Finance actor reads the same retained batch.
    var reader = finance();
    var read = read(UUID.fromString(batch.get("id").asText()), reader);
    assertThat(read.status()).isEqualTo(200);
    assertThat(read.data().get("revision").asText()).isEqualTo(batch.get("revision").asText());

    // One Finance actor issues alone: no second approver.
    var request = UUID.randomUUID();
    var issued = issue(preparer, batch, request, DUE);
    assertThat(issued.status()).as(issued.body().toString()).isEqualTo(200);
    assertThat(names(issued.data()))
        .containsExactlyInAnyOrder("batchId", "revision", "invoiceIds", "noChargeResultIds");
    assertThat(issued.data().get("revision").asText()).isEqualTo(batch.get("revision").asText());
    assertThat(issued.data().get("invoiceIds")).hasSize(2);
    assertThat(issued.data().get("noChargeResultIds")).isEmpty();
    assertThat(invoices(students)).isEqualTo(2);
    for (var invoice : issued.data().get("invoiceIds")) {
      var row =
          jdbc.queryForMap(
              "SELECT i.original_total::text AS total,i.due_date::text AS due,"
                  + " (SELECT count(*) FROM finance_invoice_line l WHERE l.invoice_id=i.id) AS lines,"
                  + " (SELECT string_agg(l.rent_revision,'') FROM finance_invoice_line l"
                  + " WHERE l.invoice_id=i.id) AS rent"
                  + " FROM finance_invoice i WHERE i.id=?::uuid",
              invoice.asText());
      assertThat(row.get("total")).isEqualTo("3100000");
      assertThat(row.get("due")).isEqualTo(DUE);
      assertThat(((Number) row.get("lines")).intValue()).isOne();
      assertThat(row.get("rent")).as("rent attribution retained").isNotNull();
    }

    // Replay: same outcome, nothing new.
    var effects = effects(students);
    var replay = issue(preparer, batch, request, DUE);
    assertThat(replay.status()).isEqualTo(200);
    assertThat(replay.data()).isEqualTo(issued.data());
    assertThat(effects(students)).isEqualTo(effects);

    // B-5: the batch now shows the current, issued results and is stale.
    var after = read(UUID.fromString(batch.get("id").asText()), reader).data();
    assertThat(after.get("stale").asBoolean()).isTrue();
    assertThat(after.get("ready").asBoolean()).isFalse();
    assertThat(after.get("cases"))
        .allSatisfy(c -> {
          assertThat(c.get("state").asText()).isEqualTo("ISSUED");
          assertThat(c.get("totalVnd").asText()).isEqualTo("3100000");
        });

    // The old revision cannot be issued again under a new request.
    var stale = issue(preparer, batch, UUID.randomUUID(), DUE);
    assertThat(stale.status()).isEqualTo(409);
    assertThat(stale.code()).isEqualTo("REVISION_CONFLICT");

    // A new preparation preserves the completed invoices; issuing it creates no second original.
    var again = prepared(preparer, students).data();
    assertThat(again.get("id").asText()).isNotEqualTo(batch.get("id").asText());
    assertThat(again.get("ready").asBoolean()).isTrue();
    var recovered = issue(preparer, again, UUID.randomUUID(), DUE);
    assertThat(recovered.status()).isEqualTo(200);
    assertThat(ids(recovered.data().get("invoiceIds")))
        .isEqualTo(ids(issued.data().get("invoiceIds")));
    assertThat(effects(students)).isEqualTo(effects);
  }

  @Test
  @Tag("AC-S2-F15-006-01")
  void aMonthIsPreparedOnlyAfterItEndsAndTheDueDateCannotPrecedeIssuance() throws Exception {
    var students = List.of(studentOf(live(twin(false)).getFirst()));
    clock.set(hanoi(LocalDate.of(2027, 3, 31), 23));
    var early = prepare(finance(), UUID.randomUUID(), students);
    assertThat(early.status()).as(early.body().toString()).isEqualTo(400);
    assertThat(early.body().get("error").get("details").get(0).get("field").asText())
        .isEqualTo("billingMonth");
    assertThat(
            number(
                "SELECT count(*) FROM finance_billing_batch b JOIN finance_billing_batch_case c"
                    + " ON c.batch_id=b.id WHERE c.student_account_id=?",
                students.getFirst()))
        .isZero();

    for (var month : List.of("2027-03-02", "2027-02-30", "03/2027"))
      assertThat(
              post(
                      PATH,
                      finance(),
                      Map.of(
                          "billingMonth", month,
                          "studentAccountIds", List.of(students.getFirst().toString()),
                          "requestId", UUID.randomUUID().toString()))
                  .status())
          .as(month)
          .isEqualTo(400);

    // Exactly at the Vietnam month end the month has ended.
    clock.set(APR_1.atStartOfDay(java.time.ZoneOffset.ofHours(7)).toInstant());
    var actor = finance();
    var batch = prepared(actor, students).data();
    // Issuance is stamped no earlier than the last publication (one shared fence), so the
    // issuance day is the later of today and that publication's Vietnam date.
    notBeforeTheLastPublication();
    var day = clock.instant().atZone(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate();
    actor = finance();
    var before = effects(students);
    var tooEarly = issue(actor, batch, UUID.randomUUID(), day.minusDays(1).toString());
    assertThat(tooEarly.status()).isEqualTo(400);
    assertThat(tooEarly.body().get("error").get("details").get(0).get("field").asText())
        .isEqualTo("dueDate");
    assertThat(effects(students)).isEqualTo(before);
    var onTheDay = issue(actor, batch, UUID.randomUUID(), day.toString());
    assertThat(onTheDay.status()).as(onTheDay.body().toString()).isEqualTo(200);
    assertThat(
            jdbc.queryForObject(
                "SELECT due_date::text FROM finance_invoice WHERE id=?::uuid",
                String.class,
                onTheDay.data().get("invoiceIds").get(0).asText()))
        .isEqualTo(day.toString());
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-005-03")
  void oneIncompleteCaseBlocksTheWholeSelectedBatchWithItsExceptionDetails() throws Exception {
    var lived = live(twin(false), twin(true));
    UUID complete = studentOf(lived.get(0));
    UUID incomplete = studentOf(lived.get(1));
    clock.set(hanoi(APR_1.plusDays(1), 9));
    var students = List.of(complete, incomplete);
    var actor = finance();
    var batch = prepared(actor, students).data();
    assertThat(batch.get("ready").asBoolean()).isFalse();
    assertThat(batch.get("stale").asBoolean()).isFalse();
    for (var c : batch.get("cases")) {
      if (c.get("studentAccountId").asText().equals(incomplete.toString())) {
        assertThat(c.get("complete").asBoolean()).isFalse();
        assertThat(c.get("totalVnd").isNull()).isTrue();
        assertThat(c.get("reasons")).extracting(JsonNode::asText).containsExactly("UNAVAILABLE");
        assertThat(c.get("lines")).extracting(l -> l.get("kind").asText()).containsExactly("RENT");
      } else {
        assertThat(c.get("complete").asBoolean()).isTrue();
        assertThat(c.get("totalVnd").asText()).isEqualTo("3100000");
      }
    }
    var before = effects(students);
    var refused = issue(actor, batch, UUID.randomUUID(), DUE);
    assertThat(refused.status()).isEqualTo(409);
    assertThat(refused.code()).isEqualTo("BILLING_BATCH_NOT_READY");
    assertThat(effects(students)).as("no invoice for any selected case").isEqualTo(before);

    // Selection bounds, duplicates, unknown fields and unknown students.
    var many = new ArrayList<UUID>();
    for (int i = 0; i < 251; i++) many.add(UUID.randomUUID());
    assertThat(prepare(actor, UUID.randomUUID(), many).status()).isEqualTo(400);
    assertThat(prepare(actor, UUID.randomUUID(), List.of()).status()).isEqualTo(400);
    assertThat(prepare(actor, UUID.randomUUID(), List.of(complete, complete)).status())
        .isEqualTo(400);
    var extra = create(UUID.randomUUID(), MARCH, List.of(complete));
    extra.put("totalVnd", "1");
    assertThat(post(PATH, actor, extra).status()).isEqualTo(400);
    assertThat(prepare(actor, UUID.randomUUID(), List.of(UUID.randomUUID())).status())
        .isEqualTo(404);
    assertThat(prepare(actor, UUID.randomUUID(), List.of(actor.accountId())).status())
        .as("a staff account is not a student")
        .isEqualTo(404);
    assertThat(effects(students)).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  void aBatchMadeStaleByANewerPreparationOrByChangedSourcesIsRejectedUntilPreparedAgain()
      throws Exception {
    var lived = live(twin(false), twin(false));
    UUID first = studentOf(lived.get(0));
    UUID moved = lived.get(1);
    clock.set(hanoi(APR_1, 9));
    checkOut(moved, hanoi(LocalDate.of(2027, 3, 21), 9));
    UUID second = studentOf(moved);
    var actor = finance();

    // A newer preparation of the same student makes the older batch stale.
    var older = prepared(actor, List.of(first)).data();
    var newer = prepared(actor, List.of(first)).data();
    var olderNow = read(UUID.fromString(older.get("id").asText()), actor).data();
    assertThat(olderNow.get("stale").asBoolean()).isTrue();
    assertThat(olderNow.get("ready").asBoolean()).isFalse();
    assertThat(
            read(UUID.fromString(newer.get("id").asText()), actor).data().get("stale").asBoolean())
        .isFalse();
    var before = effects(List.of(first));
    var refused = issue(actor, older, UUID.randomUUID(), DUE);
    assertThat(refused.status()).isEqualTo(409);
    assertThat(refused.code()).isEqualTo("REVISION_CONFLICT");
    assertThat(effects(List.of(first))).isEqualTo(before);
    // A revision the batch was not prepared with is refused too.
    var foreign =
        post(
            PATH + "/" + newer.get("id").asText() + "/issue",
            actor,
            issueBody(UUID.randomUUID(), "not-this-batch", DUE));
    assertThat(foreign.code()).isEqualTo("REVISION_CONFLICT");
    assertThat(issue(actor, newer, UUID.randomUUID(), DUE).status()).isEqualTo(200);

    // A late residency correction changes the source the preview rests on.
    var preview = prepared(actor, List.of(second)).data();
    assertThat(preview.get("cases").get(0).get("totalVnd").asText()).isEqualTo("2000000");
    clock.set(hanoi(APR_1, 10));
    correct(event(moved, "CHECKED_OUT"), hanoi(LocalDate.of(2027, 3, 11), 9));
    clock.set(hanoi(APR_1, 11));
    actor = finance();
    var unchanged = effects(List.of(second));
    var stale = issue(actor, preview, UUID.randomUUID(), DUE);
    assertThat(stale.status()).as(stale.body().toString()).isEqualTo(409);
    assertThat(stale.code()).isEqualTo("REVISION_CONFLICT");
    assertThat(effects(List.of(second))).isEqualTo(unchanged);
    var refreshed = prepared(actor, List.of(second)).data();
    assertThat(refreshed.get("cases").get(0).get("totalVnd").asText()).isEqualTo("1000000");
    var issued = issue(actor, refreshed, UUID.randomUUID(), DUE);
    assertThat(issued.status()).isEqualTo(200);
    assertThat(
            jdbc.queryForObject(
                "SELECT original_total::text FROM finance_invoice WHERE id=?::uuid",
                String.class,
                issued.data().get("invoiceIds").get(0).asText()))
        .isEqualTo("1000000");
  }

  @Test
  @Tag("AC-S2-F15-006-04")
  @Tag("AC-S2-F15-007-05")
  void aCompleteZeroMonthIsRetainedAsNoChargeWithoutAnInvoiceAndFoundAgainByARerun()
      throws Exception {
    // Allocated in a metered room but never arrived: no billed night, so no utility either.
    UUID held = studentOf(allocated(twin(true)));
    clock.set(hanoi(APR_1.plusDays(1), 9));
    var students = List.of(held);
    var actor = finance();
    var batch = prepared(actor, students).data();
    var c = batch.get("cases").get(0);
    assertThat(c.get("complete").asBoolean()).isTrue();
    assertThat(c.get("lines")).isEmpty();
    assertThat(c.get("totalVnd").asText()).isEqualTo("0");
    assertThat(batch.get("ready").asBoolean()).isTrue();

    var issued = issue(actor, batch, UUID.randomUUID(), DUE);
    assertThat(issued.status()).isEqualTo(200);
    assertThat(issued.data().get("invoiceIds")).isEmpty();
    assertThat(issued.data().get("noChargeResultIds")).hasSize(1);
    var result = issued.data().get("noChargeResultIds").get(0).asText();
    assertThat(
            jdbc.queryForObject(
                "SELECT state FROM finance_month_result WHERE id=?::uuid", String.class, result))
        .isEqualTo("NO_CHARGE");
    assertThat(invoices(students)).isZero();
    assertThat(
            number(
                "SELECT count(*) FROM finance_ledger_event WHERE source_id=?::uuid"
                    + " AND kind='NO_CHARGE_RESULT' AND signed_amount=0",
                result))
        .isOne();

    var effects = effects(students);
    var rerun = prepared(actor, students).data();
    assertThat(rerun.get("cases").get(0).get("state").asText()).isEqualTo("NO_CHARGE");
    assertThat(rerun.get("ready").asBoolean()).isTrue();
    var found = issue(actor, rerun, UUID.randomUUID(), DUE);
    assertThat(found.data().get("noChargeResultIds").get(0).asText()).isEqualTo(result);
    assertThat(effects(students)).isEqualTo(effects);
  }

  @Test
  @Tag("AC-S2-F15-006-05")
  void replaysKeepTheBatchAnInterruptedIssueLeavesNothingAndConcurrentIssuesIssueOnce()
      throws Exception {
    UUID room = twin(false), otherRoom = twin(false);
    var lived = live(room, room, otherRoom, otherRoom);
    clock.set(hanoi(APR_1.plusDays(1), 9));
    var students = List.of(studentOf(lived.get(0)), studentOf(lived.get(1)));
    var others = List.of(studentOf(lived.get(2)), studentOf(lived.get(3)));
    var actor = finance();

    // B-2: a replay returns the same batch; another payload under the request id is refused.
    var request = UUID.randomUUID();
    var batch = prepare(actor, request, students).data();
    var replay = prepare(actor, request, students);
    assertThat(replay.status()).isEqualTo(201);
    assertThat(replay.data().get("id").asText()).isEqualTo(batch.get("id").asText());
    assertThat(number("SELECT count(*) FROM finance_billing_batch WHERE request_id=?", request))
        .isOne();
    var conflict = prepare(actor, request, students.subList(0, 1));
    assertThat(conflict.status()).isEqualTo(409);
    assertThat(conflict.code()).isEqualTo("IDEMPOTENCY_CONFLICT");

    // A failure late in the issuing transaction (at the last outcome) rolls everything back.
    var before = effects(students);
    var issueRequest = UUID.randomUUID();
    jdbc.execute(
        "CREATE FUNCTION f15_batch_interrupt() RETURNS trigger LANGUAGE plpgsql AS $$"
            + " BEGIN RAISE EXCEPTION 'injected interruption'; END; $$");
    jdbc.execute(
        "CREATE TRIGGER f15_batch_interrupt BEFORE INSERT ON finance_outcome FOR EACH ROW"
            + " WHEN (NEW.owner='"
            + students.getLast()
            + "' AND NEW.type='INVOICE_ISSUED') EXECUTE FUNCTION f15_batch_interrupt()");
    Reply interrupted;
    try {
      interrupted = issue(actor, batch, issueRequest, DUE);
    } finally {
      jdbc.execute("DROP TRIGGER f15_batch_interrupt ON finance_outcome");
      jdbc.execute("DROP FUNCTION f15_batch_interrupt()");
    }
    assertThat(interrupted.status()).isEqualTo(500);
    assertThat(interrupted.body().toString()).doesNotContain("injected", "finance_");
    assertThat(effects(students)).isEqualTo(before);
    assertThat(
            number(
                "SELECT count(*) FROM finance_request WHERE request_id=?"
                    + " AND operation='BILLING_ISSUE_ADMITTED_V1'",
                issueRequest))
        .isZero();
    // Recovery: the same request now issues every selected case once.
    var recovered = issue(actor, batch, issueRequest, DUE);
    assertThat(recovered.status()).as(recovered.body().toString()).isEqualTo(200);
    assertThat(invoices(students)).isEqualTo(2);

    // Two concurrent issues of one fresh batch: one issues, the other is refused; one original
    // each.
    var shared = finance();
    var fresh = prepared(shared, others).data();
    var start = new CountDownLatch(1);
    var replies = new ArrayList<Future<Reply>>();
    try (var pool = Executors.newFixedThreadPool(2)) {
      for (int i = 0; i < 2; i++)
        replies.add(
            pool.submit(() -> {
              start.await();
              return issue(shared, fresh, UUID.randomUUID(), DUE);
            }));
      start.countDown();
      var statuses = new ArrayList<Integer>();
      var codes = new ArrayList<String>();
      for (var reply : replies) {
        var r = reply.get();
        statuses.add(r.status());
        if (r.status() != 200) codes.add(r.code());
      }
      assertThat(statuses).containsExactlyInAnyOrder(200, 409);
      assertThat(codes).singleElement().isIn("REVISION_CONFLICT", "CONCURRENT_RETRY");
    }
    assertThat(invoices(others)).isEqualTo(2);
  }

  /**
   * A student who lived in {@code room} in March, left it, and has a bed there again from 2 April,
   * so that the arrival and the March invoice line meet on one room. Returns the second assignment;
   * the clock then stands at its arrival.
   */
  private UUID returning(UUID room) {
    var student = studying();
    var lived = allocated(room, student, FEB_1, LocalDate.of(2027, 3, 31));
    var next = allocated(room, student, APR_1.plusDays(1), JUN_30);
    clock.set(ARRIVAL);
    checkIn(lived, null);
    clock.set(hanoi(LocalDate.of(2027, 3, 31), 17));
    checkOut(lived, null);
    clock.set(hanoi(APR_1.plusDays(1), 9));
    return next;
  }

  /** A resident of {@code room} for all of March who still lives there on 2 April. */
  private UUID staying(UUID room) {
    return living(List.of(room)).getFirst();
  }

  private List<UUID> living(List<UUID> rooms) {
    var lived = live(rooms.toArray(UUID[]::new));
    clock.set(hanoi(APR_1.plusDays(1), 9));
    return lived;
  }

  /**
   * The student's residency changes while their invoice is issued: the issue already holds the
   * student's guard, the change takes the rooms and then waits for that guard. Both must succeed.
   */
  private Object changedDuringTheIssue(UUID assignment, Supplier<Object> change) throws Exception {
    var student = studentOf(assignment);
    var actor = finance();
    var batch = prepared(actor, List.of(student)).data();
    var changed = new CompletableFuture<Object>();

    var issued =
        (Reply)
            whileHolding(
                // Stops the issue after it took the student's guard, before the invoice line.
                () -> jdbc.execute("LOCK TABLE finance_invoice_line IN SHARE MODE"),
                () -> issue(actor, batch, UUID.randomUUID(), DUE),
                () -> {
                  changed.completeAsync(change);
                  LockWaits.awaitWaiters(jdbc, 2);
                });

    assertThat(issued.status()).as(issued.body().toString()).isEqualTo(200);
    var result = changed.get(20, TimeUnit.SECONDS); // throws when the change was refused
    assertThat(invoices(List.of(student))).isOne();
    return result;
  }

  /** The other order: the change holds the rooms, and the issue finishes without waiting for it. */
  private Object issuedDuringTheChange(UUID assignment, Supplier<Object> change) throws Exception {
    var student = studentOf(assignment);
    var actor = finance();
    var batch = prepared(actor, List.of(student)).data();
    var before = status(assignment);

    var result =
        whileHolding(
            // Stops the change after it took the rooms, before it asks for the student's guard.
            () ->
                jdbc.queryForList(
                    "SELECT id FROM room_assignment WHERE id = ? FOR UPDATE", assignment),
            change::get,
            () -> {
              assertThat(issued(actor, batch).status()).isEqualTo(200);
              assertThat(status(assignment)).as("the change still waits").isEqualTo(before);
            });

    assertThat(invoices(List.of(student))).isOne();
    return result;
  }

  @Test
  @Tag("AC-S2-F15-006-05")
  @Tag("AC-S2-F14-002-01")
  void anArrivalDuringTheIssueOfTheStudentsInvoiceWaitsAndBothSucceed() throws Exception {
    var next = returning(twin(false));

    assertThat(changedDuringTheIssue(next, () -> checkIn(next, null)))
        .isInstanceOf(CheckInResult.class);
    assertThat(status(next)).isEqualTo("CHECKED_IN");
  }

  @Test
  @Tag("AC-S2-F15-006-05")
  @Tag("AC-S2-F14-002-01")
  void theIssueOfTheStudentsInvoiceDoesNotWaitForAnArrivalThatHoldsTheRoom() throws Exception {
    var next = returning(twin(false));

    assertThat(issuedDuringTheChange(next, () -> checkIn(next, null)))
        .isInstanceOf(CheckInResult.class);
    assertThat(status(next)).isEqualTo("CHECKED_IN");
  }

  @Test
  @Tag("AC-S2-F15-006-05")
  @Tag("AC-S2-F14-003-01")
  void aMoveDuringTheIssueOfTheStudentsInvoiceWaitsAndBothSucceed() throws Exception {
    var target = twin(false);
    var home = staying(twin(false));

    assertThat(changedDuringTheIssue(home, () -> transfer(home, target, null)))
        .isInstanceOf(TransferResult.class);
    assertThat(status(home)).isEqualTo("CHECKED_OUT");
  }

  @Test
  @Tag("AC-S2-F15-006-05")
  @Tag("AC-S2-F14-003-01")
  void theIssueOfTheStudentsInvoiceDoesNotWaitForAMoveThatHoldsTheRooms() throws Exception {
    var target = twin(false);
    var home = staying(twin(false));

    assertThat(issuedDuringTheChange(home, () -> transfer(home, target, null)))
        .isInstanceOf(TransferResult.class);
    assertThat(status(home)).isEqualTo("CHECKED_OUT");
  }

  @Test
  @Tag("AC-S2-F15-006-05")
  @Tag("AC-S2-F14-006-01")
  void aDepartureDuringTheIssueOfTheStudentsInvoiceWaitsAndBothSucceed() throws Exception {
    var home = staying(twin(false));

    assertThat(changedDuringTheIssue(home, () -> checkOut(home, null)))
        .isInstanceOf(CheckoutResult.class);
    assertThat(status(home)).isEqualTo("CHECKED_OUT");
  }

  @Test
  @Tag("AC-S2-F15-006-05")
  @Tag("AC-S2-F14-006-01")
  void theIssueOfTheStudentsInvoiceDoesNotWaitForADepartureThatHoldsTheRoom() throws Exception {
    var home = staying(twin(false));

    assertThat(issuedDuringTheChange(home, () -> checkOut(home, null)))
        .isInstanceOf(CheckoutResult.class);
    assertThat(status(home)).isEqualTo("CHECKED_OUT");
  }

  @Test
  @Tag("AC-S2-F15-006-05")
  @Tag("AC-S2-F14-003-01")
  @Tag("AC-S2-F14-006-01")
  void movesAndDeparturesRacingTheIssueOfTheirRoomsAllSucceed() throws Exception {
    var rooms = new ArrayList<UUID>();
    for (int i = 0; i < 10; i++) rooms.add(twin(false));
    var targets = List.of(twin(false), twin(false), twin(false), twin(false), twin(false));
    var residents = living(rooms);
    var actor = finance();
    for (int i = 0; i < residents.size(); i++) {
      var home = residents.get(i);
      var target = i % 2 == 0 ? targets.get(i / 2) : null;
      var batch = prepared(actor, List.of(studentOf(home))).data();
      var issued = new CompletableFuture<Reply>();
      Race.run(
          () -> issued.complete(issued(actor, batch)),
          () -> {
            if (target != null) transfer(home, target, null);
            else checkOut(home, null);
          });
      var reply = issued.join();
      if (reply.status() != 200) { // the change was first, so the prepared batch is out of date
        assertThat(reply.code()).as("repetition %d", i).isEqualTo("REVISION_CONFLICT");
        var again = prepared(actor, List.of(studentOf(home))).data();
        assertThat(issued(actor, again).status()).as("repetition %d", i).isEqualTo(200);
      }
      assertThat(status(home)).as("repetition %d", i).isEqualTo("CHECKED_OUT");
    }
    assertThat(invoices(residents.stream().map(this::studentOf).toList())).isEqualTo(10);
  }

  private Reply issued(TestSessions.Session actor, JsonNode batch) {
    try {
      return issue(actor, batch, UUID.randomUUID(), DUE);
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }

  @Test
  @Tag("AC-S2-F15-006-06")
  @Tag("BR-S2-NOT-01")
  void aRecordedIssuanceIsPublishedOnceAndARefusedOneNotAtAll() throws Exception {
    UUID free = studentOf(allocated(twin(true)));
    var lived = live(twin(false), twin(true));
    clock.set(hanoi(APR_1.plusDays(1), 9));
    UUID charged = studentOf(lived.get(0));
    UUID other = studentOf(lived.get(1));
    var students = List.of(charged, free);
    var actor = finance();
    var batch = prepared(actor, students).data();
    long outcomesBefore = effects(students).get("outcomes");
    var request = UUID.randomUUID();
    var issued = issue(actor, batch, request, DUE);
    assertThat(issued.status()).isEqualTo(200);
    var invoice = issued.data().get("invoiceIds").get(0).asText();
    var result = issued.data().get("noChargeResultIds").get(0).asText();
    assertThat(
            number(
                "SELECT count(*) FROM finance_outcome WHERE source_id=?::uuid AND owner=?"
                    + " AND type='INVOICE_ISSUED' AND stream='NOTICE'",
                invoice,
                charged))
        .isOne();
    assertThat(
            number(
                "SELECT count(*) FROM finance_outcome WHERE source_id=?::uuid"
                    + " AND type='FINANCIAL_READINESS_CHANGED' AND stream='READINESS'",
                invoice))
        .isOne();
    assertThat(
            number(
                "SELECT count(*) FROM finance_outcome o JOIN finance_month_result m"
                    + " ON m.id=o.source_id AND o.source_revision=m.current_revision_id::text"
                    + " WHERE o.source_id=?::uuid AND m.state='NO_CHARGE'"
                    + " AND o.type='FINANCIAL_READINESS_CHANGED' AND o.stream='READINESS'",
                result))
        .isOne();
    var published = effects(students);
    assertThat(published.get("outcomes")).isEqualTo(outcomesBefore + 3);
    assertThat(issue(actor, batch, request, DUE).data()).isEqualTo(issued.data());
    assertThat(effects(students)).isEqualTo(published);

    // A refused issuance publishes nothing.
    var blocked = prepared(actor, List.of(other)).data();
    var quiet = effects(List.of(other));
    assertThat(issue(actor, blocked, UUID.randomUUID(), DUE).status()).isEqualTo(409);
    assertThat(effects(List.of(other))).isEqualTo(quiet);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-001-05")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void onlyAnActiveFinanceActorReadsOrWritesAndUnsafeCallsNeedTheCsrfToken() throws Exception {
    var students = residents(twin(false), 1);
    var actor = finance();
    var batch = prepared(actor, students).data();
    UUID id = UUID.fromString(batch.get("id").asText());
    var before = effects(students);

    assertThat(read(id, null).status()).isEqualTo(401);
    var accommodation = sessions.staff("f15-batch-acc", RoleCode.ACCOMMODATION_STAFF);
    assertThat(read(id, accommodation).status()).isEqualTo(403);
    assertThat(prepare(accommodation, UUID.randomUUID(), students).status()).isEqualTo(403);
    assertThat(issue(accommodation, batch, UUID.randomUUID(), DUE).status()).isEqualTo(403);
    assertThat(read(UUID.randomUUID(), actor).status()).isEqualTo(404);
    assertThat(send(get(PATH + "/not-a-batch"), actor).status()).isEqualTo(400);
    assertThat(
            post(
                    PATH + "/" + UUID.randomUUID() + "/issue",
                    actor,
                    issueBody(UUID.randomUUID(), "r", DUE))
                .status())
        .isEqualTo(404);
    var noCsrf =
        send(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                    PATH + "/" + id + "/issue")
                .contentType("application/json")
                .content(
                    json.writeValueAsString(
                        issueBody(UUID.randomUUID(), batch.get("revision").asText(), DUE))),
            actor);
    assertThat(noCsrf.status()).isEqualTo(403);
    assertThat(noCsrf.code()).isEqualTo("CSRF_INVALID");
    assertThat(effects(students)).isEqualTo(before);

    // Revoking the Finance role takes effect on the next request.
    jdbc.update(
        "DELETE FROM account_role WHERE account_id=? AND role_code='FINANCE_STAFF'",
        actor.accountId());
    assertThat(read(id, actor).status()).isEqualTo(403);
    assertThat(issue(actor, batch, UUID.randomUUID(), DUE).status()).isEqualTo(403);
    assertThat(effects(students)).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-04")
  void aBatchWhoseIssuedResultWasReopenedShowsItsCurrentPreviewAndIsStale() throws Exception {
    var students = residents(twin(false), 2);
    var actor = finance();
    var batch = prepared(actor, students).data();
    var issued = issue(actor, batch, UUID.randomUUID(), DUE);
    assertThat(issued.status()).isEqualTo(200);
    var invoice = UUID.fromString(issued.data().get("invoiceIds").get(0).asText());

    // Reopen the first invoice's result with a verified source correction (B-5: GET follows it).
    // The correction must not be dated before the issued revision.
    notBeforeTheLastPublication();
    var current =
        jdbc.queryForMap(
            "SELECT m.id,m.revision,m.student_account_id,CAST(v.basis_json AS text) AS basis,"
                + " CAST(v.source_coverage_json AS text) AS coverage FROM finance_invoice i"
                + " JOIN finance_month_result m ON m.id=i.month_result_id"
                + " JOIN finance_month_result_revision v ON v.id=m.current_revision_id"
                + " WHERE i.id=?",
            invoice);
    UUID evidence = UUID.randomUUID(), correction = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO finance_evidence(id,kind,content,sha256,size_bytes,media_type,actor_id,"
            + "created_at,retention_held) VALUES (?,'CORRECTION',decode('01','hex'),"
            + "encode(sha256(decode('01','hex')),'hex'),1,'text/plain',?,?,false)",
        evidence,
        actor.accountId(),
        java.sql.Timestamp.from(clock.instant()));
    jdbc.update(
        "INSERT INTO finance_source_correction(id,source_kind,source_id,previous_revision,"
            + "corrected_revision,evidence_reference,reason,actor_id,recorded_at)"
            + " VALUES (?,'READING',?,'1','2',?,'Synthetic correction',?,?)",
        correction,
        UUID.randomUUID(),
        evidence,
        actor.accountId(),
        java.sql.Timestamp.from(clock.instant()));
    var tx = new org.springframework.transaction.support.TransactionTemplate(transactions);
    tx.executeWithoutResult(s ->
        resultWrites.reopen(
            (UUID) current.get("id"),
            ((Number) current.get("revision")).longValue(),
            correction,
            (String) current.get("basis"),
            (String) current.get("coverage"),
            actor.accountId(),
            clock.instant()));

    // The clock may have moved past the first session.
    var reader = finance();
    var read = read(UUID.fromString(batch.get("id").asText()), reader);
    assertThat(read.status()).as(read.body().toString()).isEqualTo(200);
    assertThat(read.data().get("stale").asBoolean()).isTrue();
    assertThat(read.data().get("ready").asBoolean()).isFalse();
    for (var c : read.data().get("cases")) {
      var reopened =
          c.get("studentAccountId").asText().equals(current.get("student_account_id").toString());
      assertThat(c.get("state").asText()).isEqualTo(reopened ? "PREVIEW" : "ISSUED");
      assertThat(c.get("totalVnd").asText()).isEqualTo("3100000");
    }
    // The reopened result is corrected by adjustment, never prepared again as an original.
    var before = effects(students);
    var refused = prepare(reader, UUID.randomUUID(), students);
    assertThat(refused.status()).isEqualTo(409);
    assertThat(refused.code()).isEqualTo("BILLING_BATCH_NOT_READY");
    assertThat(effects(students)).isEqualTo(before);
  }
}
