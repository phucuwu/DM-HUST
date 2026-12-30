package vn.edu.hust.dmhust.platform.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.support.EnableAllOptInRoutes;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.fixtures.FixtureSecurity;

/**
 * AC-S1-F01-003-06 and 003-07: the packaged service, booted under {@code local} <b>without</b> the
 * test fixtures, documents only the operations it implements (none in S1-F01; FR-012), answers
 * every other {@code /api} path with 404, and marks no envelope field PROVISIONAL (every field was
 * agreed, contracts/platform-http.md).
 */
@AutoConfigureMockMvc
@ActiveProfiles("local")
@EnableAllOptInRoutes
class OpenApiContentIT extends PostgresIT {

  private static final List<String> ENVELOPE_SCHEMAS =
      List.of("ApiResponse", "ApiErrorResponse", "ApiError", "FieldError", "PageResponse");

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;

  /**
   * Every operation the packaged service implements, as {@code METHOD path}. S1-F01 shipped none;
   * later features add exactly the operations they implement (FR-012), so a placeholder, or an
   * operation added without being listed here, fails this test.
   */
  private static final Set<String> IMPLEMENTED_OPERATIONS =
      Set.of(
          // S1-F02 US10 (T036)
          "POST /api/auth/register",
          // S1-F02 US11 (T044, T045)
          "POST /api/auth/login",
          "GET /api/me",
          // S1-F02 US3 (T052 to T054)
          "GET /api/auth/csrf",
          "POST /api/auth/logout",
          "POST /api/auth/refresh",
          // S1-F02 US13 (T064)
          "GET /api/me/student-profile",
          "PUT /api/me/student-profile",
          "GET /api/student-profiles",
          "POST /api/student-profiles/{accountId}/approve",
          "POST /api/student-profiles/{accountId}/reject",
          // S1-F02 US12 (T069, T070)
          "GET /api/occupancy",
          "GET /api/occupancy/rent-history",
          "GET /api/occupancy/capacity-history",
          "POST /api/me/password",
          "POST /api/accounts/{accountId}/password-reset",
          // S2-F12 slice S5: public account recovery
          "POST /api/auth/temporary-password/replacement-requests",
          "POST /api/auth/temporary-password/confirmations",
          "POST /api/auth/password-reset-requests",
          "POST /api/auth/password-resets",
          // S2-F12 slice S6: staff accounts
          "GET /api/staff-accounts",
          "POST /api/staff-accounts",
          "PUT /api/staff-accounts/{accountId}/roles",
          // S2-F12 slice S10: Google linking and sign-in
          "POST /api/auth/google/sign-in-requests",
          "GET /api/auth/google/callback",
          "GET /api/me/google-identity",
          "POST /api/me/google-identity/link-requests",
          // S2-F12 slice S9: a student's own supporting files
          "GET /api/me/profile/evidence-files",
          "POST /api/me/profile/evidence-files",
          "POST /api/me/profile/evidence-files/{slot}/remove",
          "GET /api/me/profile/evidence-files/{fileId}/content",
          // S2-F12 slice S7: Accommodation Staff building access
          "GET /api/staff-building-access",
          "PUT /api/staff-building-access/{accountId}",
          // S1-F03 (specs/003-student-accounts/contracts/student-api.yaml, SD-07)
          "GET /api/me/home",
          // S2-F17 US-002 (T023)
          "GET /api/me/notices",
          "POST /api/me/notices/{noticeId}/read",
          "POST /api/me/notices/{noticeId}/open",
          "GET /api/me/notification-preference",
          "PUT /api/me/notification-preference",
          "GET /api/notice-failures",
          "POST /api/notice-failures/{deliveryId}/retry",
          // S2-F17 US-008 (T042)
          "GET /api/audit-history",
          // S2-F17 US-006 and US-007 (T029, T034)
          "GET /api/finance/debt-report",
          "GET /api/finance/debt-report.csv",
          // S2-F15 billing batches (record 31; contracts/billing-batch-read-prerequisites.md)
          "POST /api/finance/billing-batches",
          "GET /api/finance/billing-batches/{batchId}",
          "POST /api/finance/billing-batches/{batchId}/issue",
          // S2-F15 metering, tariffs, evidence, invoices and corrections (record 31;
          // specs/015-s2-metering-billing/contracts/http-api.md)
          "GET /api/finance/meters",
          "POST /api/finance/meters",
          "GET /api/finance/meters/{meterId}",
          "GET /api/finance/meters/{meterId}/assignments",
          "POST /api/finance/meters/{meterId}/assignments",
          "POST /api/finance/meter-replacements",
          "POST /api/finance/meter-imports",
          "GET /api/finance/meter-imports/{importId}",
          "GET /api/finance/meter-imports/{importId}/rows",
          "POST /api/finance/meter-imports/{importId}/accept",
          "POST /api/finance/meter-imports/{importId}/resubmissions",
          "GET /api/finance/readings",
          "GET /api/finance/readings/{readingId}/history",
          "POST /api/finance/readings/{readingId}/corrections",
          "GET /api/finance/utility-tariffs",
          "POST /api/finance/utility-tariffs",
          "GET /api/finance/utility-tariffs/{tariffId}",
          "GET /api/finance/utility-tariffs/{tariffId}/history",
          "POST /api/finance/utility-tariffs/{tariffId}/amendments",
          "POST /api/finance/evidence",
          "GET /api/finance/evidence/{evidenceId}",
          "GET /api/finance/evidence/{evidenceId}/content",
          "GET /api/finance/billing-results/{resultId}",
          "GET /api/finance/billing-results/{resultId}/history",
          "POST /api/finance/billing-results/{resultId}/reopen",
          "POST /api/finance/balance-references",
          "GET /api/finance/invoices",
          "GET /api/finance/invoices/{invoiceId}",
          "GET /api/finance/invoices/{invoiceId}/adjustments",
          "POST /api/finance/invoices/{invoiceId}/adjustments",
          "GET /api/me/student-profile/history",
          "GET /api/me/student-profile/correction-requests",
          "POST /api/me/student-profile/correction-requests",
          "GET /api/students",
          "GET /api/students/{accountId}",
          "PATCH /api/students/{accountId}",
          "POST /api/accounts/{accountId}/deactivate",
          "POST /api/accounts/{accountId}/reactivate",
          "GET /api/correction-requests",
          "POST /api/correction-requests/{requestId}/approve",
          "POST /api/correction-requests/{requestId}/reject",
          // S1-F04 (T068): the 13 routes of specs/004-housing/contracts/housing-api.md, all
          // mutations, plus the six FE-04 directory reads. No rent mutation or room/type delete.
          "GET /api/buildings",
          "GET /api/buildings/{buildingId}",
          "GET /api/room-types",
          "GET /api/room-types/{roomTypeId}",
          "GET /api/rooms",
          "GET /api/rooms/{roomId}",
          "POST /api/buildings",
          "PATCH /api/buildings/{buildingId}",
          "POST /api/buildings/{buildingId}/deactivate",
          "POST /api/buildings/{buildingId}/reactivate",
          "DELETE /api/buildings/{buildingId}",
          "POST /api/room-types",
          "PATCH /api/room-types/{roomTypeId}",
          "POST /api/room-types/{roomTypeId}/capacity-versions",
          "POST /api/room-types/{roomTypeId}/deactivate",
          "POST /api/room-types/{roomTypeId}/reactivate",
          "POST /api/rooms",
          "PATCH /api/rooms/{roomId}",
          "POST /api/rooms/{roomId}/status",
          // S2-F13 S1 (specs/013-s2-applications/contracts/http-api.md): intakes
          "GET /api/intakes",
          "GET /api/intakes/{intakeId}",
          "POST /api/intakes",
          "PATCH /api/intakes/{intakeId}",
          "POST /api/intakes/{intakeId}/publish",
          "POST /api/intakes/{intakeId}/cancel",
          "GET /api/me/intakes",
          "GET /api/me/invoices",
          "GET /api/me/invoices/{id}",
          "GET /api/me/payment-actions/{actionId}/invoices",
          "POST /api/me/invoices/{id}/payment-claims",
          "POST /api/me/payment-claims/{id}/withdraw",
          "GET /api/me/payment-claims/{id}/evidence",
          "GET /api/finance/payment-claims",
          "GET /api/finance/payment-claims/{id}/evidence",
          "GET /api/finance/receiving-instructions",
          "POST /api/finance/receiving-instructions",
          "PUT /api/finance/receiving-instructions/{versionId}/qr",
          "GET /api/me/invoices/{id}/transfer-instructions",
          "POST /api/finance/payment-claims/{id}/confirm",
          "GET /api/finance/receipts/{id}/bank-evidence",
          "GET /api/finance/receipt-exceptions",
          "POST /api/finance/receipt-exceptions",
          "POST /api/finance/payment-claims/{id}/reject",
          "POST /api/finance/postings/{id}/correct",
          // S2-F13 S3: the student's own applications
          "POST /api/me/applications",
          "GET /api/me/applications",
          "GET /api/me/applications/{applicationId}",
          "PATCH /api/me/applications/{applicationId}",
          "POST /api/me/applications/{applicationId}/withdraw",
          // S2-F13 S4: staff review and appeals
          "POST /api/me/applications/{applicationId}/appeals",
          "GET /api/applications",
          "GET /api/applications/{applicationId}",
          "POST /api/applications/{applicationId}/approve",
          "POST /api/applications/{applicationId}/reject",
          "GET /api/appeals",
          "POST /api/appeals/{appealId}/uphold",
          "POST /api/appeals/{appealId}/dismiss",
          // S2-F13 S7: the priority files of an application
          "GET /api/applications/{applicationId}/evidence",
          "GET /api/applications/{applicationId}/evidence/{fileId}",
          // S2-F13 S8: the files of an appeal
          "GET /api/appeals/{appealId}/files",
          "GET /api/appeals/{appealId}/files/{fileId}",
          // S2-F13 S5: the shared queue
          "GET /api/allocation-queue",
          // S2-F14 S1 (T034): S-1 to S-4 of specs/014-s2-allocation-residency/contracts/http-api.md
          "GET /api/me/room-assignments",
          "GET /api/me/room-assignments/{assignmentId}",
          "POST /api/me/room-assignments/{assignmentId}/cancellation-requests",
          "POST /api/me/cancellation-requests/{requestId}/withdraw",
          // S2-F14 S3 (T072): T-1 and T-2
          "GET /api/allocation-candidates",
          "GET /api/room-assignments",
          "GET /api/room-assignments/{assignmentId}",
          "POST /api/room-assignments/{assignmentId}/check-in",
          "POST /api/room-assignments/{assignmentId}/transfer",
          "POST /api/room-assignments/{assignmentId}/checkout",
          "POST /api/room-assignments/{assignmentId}/cancel",
          "GET /api/cancellation-requests",
          "POST /api/cancellation-requests/{requestId}/approve",
          "POST /api/cancellation-requests/{requestId}/reject",
          "GET /api/no-show-review",
          "GET /api/overstay-conflicts",
          "GET /api/enrollment-review",
          "POST /api/residency-events/{eventId}/corrections",
          "POST /api/residency-events/{eventId}/reversal",
          // S2-F14 S5 (T135): T-17 to T-19
          "GET /api/clearances",
          "GET /api/clearances/{clearanceId}",
          "GET /api/clearance-review-items",
          "POST /api/clearance-review-items/{reviewItemId}/resolve",
          "POST /api/room-assignments",
          // S2-F15 Finance routes, each behind its own dms.finance.*.enabled property, all on here
          // (S3-F21 AC-S3-F21-001-01; EnableAllOptInRoutes)
          "POST /api/finance/balance-references",
          "GET /api/finance/billing-results/{resultId}",
          "GET /api/finance/billing-results/{resultId}/history",
          "POST /api/finance/billing-results/{resultId}/reopen",
          "GET /api/finance/evidence/{evidenceId}",
          "GET /api/finance/evidence/{evidenceId}/content",
          "POST /api/finance/evidence",
          "POST /api/finance/invoices/{invoiceId}/adjustments",
          "GET /api/finance/invoices/{invoiceId}",
          "GET /api/finance/invoices",
          "GET /api/finance/invoices/{invoiceId}/adjustments",
          "POST /api/finance/meters/{meterId}/assignments",
          "GET /api/finance/meters/{meterId}/assignments",
          "POST /api/finance/meters",
          "GET /api/finance/meters",
          "GET /api/finance/meters/{meterId}",
          "GET /api/finance/meter-imports/{importId}",
          "GET /api/finance/meter-imports/{importId}/rows",
          "POST /api/finance/meter-imports/{importId}/accept",
          "POST /api/finance/meter-imports",
          "POST /api/finance/meter-imports/{importId}/resubmissions",
          "POST /api/finance/meter-replacements",
          "GET /api/finance/readings",
          "GET /api/finance/readings/{readingId}/history",
          "POST /api/finance/readings/{readingId}/corrections",
          "GET /api/finance/utility-tariffs",
          "GET /api/finance/utility-tariffs/{tariffId}",
          "GET /api/finance/utility-tariffs/{tariffId}/history",
          "POST /api/finance/utility-tariffs",
          "POST /api/finance/utility-tariffs/{tariffId}/amendments");

  @Test
  @Tag("AC-S1-F01-003-06")
  @Tag("AC-S3-F21-001-01")
  @Tag("AC-S3-F21-001-03")
  void thePackagedServiceDocumentsOnlyImplementedOperations() throws Exception {
    JsonNode paths = apiDocs().get("paths");
    assertThat(paths.isObject()).isTrue();
    Set<String> documented = new TreeSet<>();
    for (var path : paths.properties()) {
      for (var operation : path.getValue().properties()) {
        documented.add(operation.getKey().toUpperCase() + " " + path.getKey());
      }
    }
    assertThat(documented).containsExactlyInAnyOrderElementsOf(IMPLEMENTED_OPERATIONS);
  }

  @Test
  @Tag("AC-S1-F01-003-06")
  void anAuthenticatedCallToAnyApiPathIs404InTheEnvelope() throws Exception {
    for (String path : List.of("/api/anything", "/api/no-such-resource", "/api/fixtures/items")) {
      MockHttpServletResponse response =
          mvc.perform(get(path).with(FixtureSecurity.testUser())).andReturn().getResponse();
      assertThat(response.getStatus()).as(path).isEqualTo(404);
      EnvelopeIT.assertErrorEnvelope(json.readTree(response.getContentAsString()), "NOT_FOUND");
    }
  }

  @Test
  @Tag("AC-S1-F01-003-07")
  void theEnvelopeSchemasAreDocumentedAndNoneIsProvisional() throws Exception {
    JsonNode schemas = apiDocs().path("components").path("schemas");
    for (String name : ENVELOPE_SCHEMAS) {
      assertThat(schemas.has(name)).as(name).isTrue();
      assertThat(schemas.get(name).path("description").asText()).as(name).isNotBlank();
    }
    List<String> descriptions = new ArrayList<>();
    collectDescriptions(schemas, descriptions);
    assertThat(descriptions).isNotEmpty().noneMatch(d -> d.toUpperCase().contains("PROVISIONAL"));
  }

  @Test
  void exportsLiveOpenApiSchemaToTarget() throws Exception {
    JsonNode doc = apiDocs();
    assertThat(doc.path("openapi").asText()).startsWith("3.");
    assertThat(doc.path("info").path("title").asText()).isNotBlank();
    assertThat(doc.path("info").path("version").asText()).isNotBlank();
    assertThat(doc.path("paths").isObject()).isTrue();
    assertThat(doc.path("components").path("schemas").isObject()).isTrue();
    doc.path("paths")
        .properties()
        .forEach(path ->
            path.getValue()
                .properties()
                .forEach(op -> {
                  assertThat(op.getValue().path("operationId").asText())
                      .as(op.getKey() + " " + path.getKey() + " operationId")
                      .isNotBlank();
                  assertThat(op.getValue().path("responses").isObject())
                      .as(op.getKey() + " " + path.getKey() + " responses")
                      .isTrue();
                }));

    Path targetDir =
        Files.isDirectory(Path.of("backend")) ? Path.of("backend", "target") : Path.of("target");
    Path output = targetDir.resolve("openapi.json");
    Files.createDirectories(output.getParent());
    Files.writeString(output, json.writerWithDefaultPrettyPrinter().writeValueAsString(doc));
    assertThat(Files.isRegularFile(output)).isTrue();
    assertThat(Files.size(output)).isGreaterThan(0L);
  }

  /**
   * AC-S3-F21-001-01 and 001-02 (access part): every opt-in operation names its property, and every
   * operation is either marked public or carries the session requirement.
   */
  @Test
  @Tag("AC-S3-F21-001-01")
  @Tag("AC-S3-F21-001-02")
  void everyOperationDocumentsItsAccessAndOptIn() throws Exception {
    JsonNode doc = apiDocs();
    assertThat(doc.at("/components/securitySchemes/dmsSession/in").asText()).isEqualTo("cookie");
    List<String> problems = new ArrayList<>();
    int optIn = 0;
    for (var path : doc.path("paths").properties()) {
      for (var entry : path.getValue().properties()) {
        String id = entry.getKey().toUpperCase() + " " + path.getKey();
        JsonNode op = entry.getValue();
        boolean open = op.path("x-dms-public").asBoolean(false);
        if (path.getKey().startsWith("/api/finance/") && !path.getKey().contains("debt-report")) {
          if (!op.path("x-dms-opt-in").asText().startsWith("dms.finance.")) {
            problems.add(id + ": no x-dms-opt-in");
          } else {
            optIn++;
          }
        }
        if (!open && !op.path("security").toString().contains("dmsSession")) {
          problems.add(id + ": no session requirement");
        }
        if (open && op.path("security").size() != 0) {
          problems.add(id + ": public but has a security requirement");
        }
      }
    }
    assertThat(problems).isEmpty();
    assertThat(optIn).isEqualTo(30);
  }

  /**
   * AC-S3-F21-001-03: the published copy {@code docs/api/openapi.json} equals the live document.
   * Regenerate it with {@code -Ddms.docs.write-published=true}.
   */
  @Test
  @Tag("AC-S3-F21-001-03")
  void thePublishedCopyMatchesTheLiveDocument() throws Exception {
    String live = json.writerWithDefaultPrettyPrinter().writeValueAsString(apiDocs()) + "\n";
    Path root = Files.isDirectory(Path.of("backend")) ? Path.of(".") : Path.of("..");
    Path published = root.resolve("docs/api/openapi.json");
    if (Boolean.getBoolean("dms.docs.write-published")) {
      Files.createDirectories(published.getParent());
      Files.writeString(published, live);
    }
    assertThat(Files.isRegularFile(published)).as(published.toString()).isTrue();
    assertThat(json.readTree(Files.readString(published)))
        .as("docs/api/openapi.json is stale; rerun with -Ddms.docs.write-published=true")
        .isEqualTo(json.readTree(live));
  }

  private JsonNode apiDocs() throws Exception {
    MockHttpServletResponse response = mvc.perform(get("/v3/api-docs")).andReturn().getResponse();
    assertThat(response.getStatus()).isEqualTo(200);
    return json.readTree(response.getContentAsString());
  }

  private static void collectDescriptions(JsonNode node, List<String> out) {
    if (node.isObject()) {
      for (var e : node.properties()) {
        if (e.getKey().equals("description") && e.getValue().isTextual()) {
          out.add(e.getValue().asText());
        } else {
          collectDescriptions(e.getValue(), out);
        }
      }
    } else if (node.isArray()) {
      node.forEach(child -> collectDescriptions(child, out));
    }
  }
}
