package vn.edu.hust.dmhust.modules.application.support;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.HttpMethod;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;

/**
 * Base of the intake HTTP tests: the housing web test context (fixed clock {@link #NOW}, test
 * principals with real accounts), plus intake shortcuts. Each intake built here gets its own year,
 * from 2101 on, so intakes of different tests never overlap (001-06).
 */
public abstract class IntakeWebIT extends HousingWebIT {

  private static final AtomicInteger YEARS = new AtomicInteger(2100);

  /** A year no other intake of this run uses. */
  protected static int freshYear() {
    return YEARS.incrementAndGet();
  }

  /** A Vietnam local time as an instant. */
  protected static Instant vn(int year, String monthDayTime) {
    return java.time.LocalDateTime.parse(year + "-" + monthDayTime)
        .toInstant(ZoneOffset.ofHours(7));
  }

  protected Response asStaff(HttpMethod method, String path, String body) {
    return call(method, path, body, HousingPrincipals.ACCOMMODATION_STAFF.auth());
  }

  protected Response asStudent(HttpMethod method, String path, String body) {
    return call(method, path, body, HousingPrincipals.STUDENT.auth());
  }

  /**
   * A complete draft in {@code year}: open 1 to 15 June, stay 15 August to 30 June next year,
   * allocation closes 15 July; no review deadline unless {@code extra} gives one.
   */
  protected static String draftJson(int year, String name, String extra) {
    return intakeJson(
        name,
        vn(year, "06-01T08:00:00"),
        vn(year, "06-15T17:00:00"),
        vn(year, "07-15T17:00:00"),
        year,
        extra);
  }

  protected static String intakeJson(
      String name,
      Instant opensAt,
      Instant closesAt,
      Instant allocationClosesAt,
      int stayYear,
      String extra) {
    return "{\"name\":\""
        + name
        + "\",\"opensAt\":\""
        + opensAt
        + "\",\"closesAt\":\""
        + closesAt
        + "\",\"stayStart\":\""
        + LocalDate.of(stayYear, 8, 15)
        + "\",\"stayEnd\":\""
        + LocalDate.of(stayYear + 1, 6, 30)
        + "\",\"allocationClosesAt\":\""
        + allocationClosesAt
        + "\",\"eligibilityText\":\"Sinh viên đang học\""
        + ",\"documentRules\":{\"DISABILITY\":[\"Giấy xác nhận khuyết tật\"],"
        + "\"FINANCIAL_HARDSHIP\":[\"Giấy xác nhận hộ nghèo\"]}"
        + (extra == null ? "" : "," + extra)
        + "}";
  }

  /** The same body with {@code "version"} first, for PATCH. */
  protected static String withVersion(String body, long version) {
    return "{\"version\":" + version + "," + body.substring(1);
  }

  protected Response createIntake(String body) {
    return asStaff(HttpMethod.POST, "/api/intakes", body);
  }

  protected UUID draftIntake(int year) {
    Response r = createIntake(draftJson(year, "Đợt " + year, null));
    if (r.status() != 201) {
      throw new IllegalStateException("intake not created: " + r);
    }
    return r.id();
  }

  protected Response publish(UUID id, long version) {
    return asStaff(HttpMethod.POST, "/api/intakes/" + id + "/publish", versionJson(version));
  }

  protected Response cancel(UUID id, long version) {
    return asStaff(HttpMethod.POST, "/api/intakes/" + id + "/cancel", versionJson(version));
  }

  protected long intakeVersion(UUID id) {
    return count("SELECT version FROM intake WHERE id = ?", id);
  }

  /** A published intake in a fresh year. */
  protected UUID publishedIntake() {
    UUID id = draftIntake(freshYear());
    Response r = publish(id, intakeVersion(id));
    if (r.status() != 200) {
      throw new IllegalStateException("intake not published: " + r);
    }
    return id;
  }

  protected static String versionJson(long version) {
    return "{\"version\":" + version + "}";
  }
}
