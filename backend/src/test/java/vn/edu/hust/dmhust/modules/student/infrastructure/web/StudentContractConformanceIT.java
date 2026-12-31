package vn.edu.hust.dmhust.modules.student.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.support.OpenApiContractSupport;

/**
 * S1-F03 T057: the generated OpenAPI document matches {@code
 * specs/003-student-accounts/contracts/student-api.yaml} for the S1-F03 operations: the same
 * operations with the same ids, response status codes, request-body fields/requiredness, nested
 * correction changes, path parameters, and response data schemas. Every error code the student
 * module raises is in the contract's list.
 */
@ActiveProfiles("local")
class StudentContractConformanceIT extends StudentApiIT {

  private static final Path CONTRACT =
      OpenApiContractSupport.repoPath(
          "specs", "003-student-accounts", "contracts", "student-api.yaml");
  private static final Path IDENTITY_CONTRACT =
      OpenApiContractSupport.repoPath(
          "specs", "002-identity-session", "contracts", "identity-api.yaml");
  private static final Path OCCUPANCY_CONTRACT =
      OpenApiContractSupport.repoPath(
          "specs", "005-occupancy-read-access", "contracts", "occupancy-api.yaml");
  private static final List<String> HOUSING_PREFIXES =
      List.of(
          "/api/buildings",
          "/api/room-types",
          "/api/rooms",
          "/api/intakes",
          "/api/me/intakes",
          // S2-F13 slice S3: specs/013-s2-applications/contracts/http-api.md
          "/api/me/applications",
          // S2-F13 slice S4
          "/api/applications",
          "/api/appeals",
          "/api/allocation-queue",
          "/api/staff-building-access",
          // S2-F17: specs/017-s2-notifications-reports/contracts/http-api.md
          "/api/me/notices",
          "/api/audit-history",
          "/api/finance/debt-report",
          // S2-F15: specs/015-s2-metering-billing/contracts/http-api.md
          "/api/finance/billing-batches",
          "/api/finance/meters",
          "/api/finance/meter-replacements",
          "/api/finance/meter-imports",
          "/api/finance/readings",
          "/api/finance/utility-tariffs",
          "/api/finance/evidence",
          "/api/finance/billing-results",
          "/api/finance/balance-references",
          "/api/finance/invoices",
          "/api/me/notification-preference",
          "/api/notice-failures");

  /** S2-F14: specs/014-s2-allocation-residency/contracts/accommodation-api.yaml. */
  private static final List<String> ACCOMMODATION_PREFIXES =
      List.of(
          "/api/me/room-assignments",
          "/api/me/cancellation-requests",
          "/api/allocation-candidates",
          "/api/room-assignments",
          "/api/cancellation-requests",
          "/api/clearance",
          "/api/no-show-review",
          "/api/overstay-conflicts",
          "/api/enrollment-review",
          "/api/residency-events");

  private static final Pattern RAISED =
      Pattern.compile("DomainException\\.(?:conflict|forbidden)\\(\\s*\"([A-Z_]+)\"");

  private JsonNode contract;
  private JsonNode generated;

  @BeforeEach
  void documents() throws Exception {
    contract = OpenApiContractSupport.loadYaml(json, CONTRACT);
    JsonNode identity = OpenApiContractSupport.loadYaml(json, IDENTITY_CONTRACT);
    JsonNode occupancy = OpenApiContractSupport.loadYaml(json, OCCUPANCY_CONTRACT);
    Set<String> excludedPaths = new TreeSet<>();
    identity.get("paths").propertyNames().forEach(excludedPaths::add);
    occupancy.get("paths").propertyNames().forEach(excludedPaths::add);
    JsonNode fullDocs = OpenApiContractSupport.fetchApiDocs(mvc, json);
    generated =
        OpenApiContractSupport.retainPaths(
            fullDocs,
            path ->
                !excludedPaths.contains(path)
                    && !path.equals("/api/me/invoices")
                    && !path.equals("/api/me/invoices/{id}")
                    && !path.equals("/api/me/payment-actions/{actionId}/invoices")
                    && !path.equals("/api/me/adjustments/{adjustmentId}/invoice")
                    && !path.startsWith("/api/me/residency-events")
                    && !path.equals("/api/me/invoices/{id}/payment-claims")
                    && !path.equals("/api/me/payment-claims/{id}/withdraw")
                    && !path.equals("/api/me/payment-claims/{id}/evidence")
                    && !path.equals("/api/finance/payment-claims")
                    && !path.equals("/api/finance/payment-claims/{id}/evidence")
                    && !path.equals("/api/finance/receiving-instructions")
                    && !path.equals("/api/finance/receiving-instructions/{versionId}/qr")
                    && !path.equals("/api/me/invoices/{id}/transfer-instructions")
                    && !path.equals("/api/finance/payment-claims/{id}/confirm")
                    && !path.equals("/api/finance/receipts/{id}/bank-evidence")
                    && !path.equals("/api/finance/receipt-exceptions")
                    && !path.equals("/api/finance/payment-claims/{id}/reject")
                    && !path.equals("/api/finance/postings/{id}/correct")
                    && HOUSING_PREFIXES.stream().noneMatch(path::startsWith)
                    && ACCOMMODATION_PREFIXES.stream().noneMatch(path::startsWith));
  }

  @Test
  @Tag("AC-S1-F03-007-01")
  void theSameOperationsWithTheSameIds() {
    assertThat(OpenApiContractSupport.operations(generated))
        .isEqualTo(OpenApiContractSupport.operations(contract));
  }

  @Test
  @Tag("AC-S1-F03-007-01")
  void theSameResponseStatusCodes() {
    assertThat(OpenApiContractSupport.responseCodes(generated))
        .isEqualTo(OpenApiContractSupport.responseCodes(contract));
  }

  @Test
  @Tag("AC-S1-F03-007-01")
  void theSameRequestBodyFieldsAndRequiredness() {
    assertThat(OpenApiContractSupport.requestFields(generated))
        .isEqualTo(OpenApiContractSupport.requestFields(contract));
    assertThat(OpenApiContractSupport.requestRequiredFields(generated))
        .isEqualTo(OpenApiContractSupport.requestRequiredFields(contract));

    JsonNode actualInput =
        OpenApiContractSupport.resolveSchema(
            generated,
            generated.at(
                "/paths/~1api~1me~1student-profile~1correction-requests/post/requestBody/content/application~1json/schema"));
    assertThat(actualInput.at("/properties/changes/type").asText()).isEqualTo("object");
  }

  @Test
  @Tag("AC-S1-F03-007-01")
  void theSamePathParametersAndEnvelopeSchema() {
    Map<String, Map<String, String>> expectedParams =
        OpenApiContractSupport.queryAndPathParameters(contract);
    Map<String, Map<String, String>> actualParams =
        OpenApiContractSupport.queryAndPathParameters(generated);
    for (String opKey :
        List.of(
            "GET /api/students/{accountId}",
            "PATCH /api/students/{accountId}",
            "POST /api/accounts/{accountId}/deactivate",
            "POST /api/accounts/{accountId}/reactivate",
            "POST /api/correction-requests/{requestId}/approve",
            "POST /api/correction-requests/{requestId}/reject")) {
      assertThat(actualParams.get(opKey))
          .as(opKey + " parameters")
          .isEqualTo(expectedParams.get(opKey));
    }
    assertThat(generated.at("/components/schemas/ApiResponse/properties").propertyNames())
        .contains("success", "data", "message");
  }

  @Test
  @Tag("AC-S1-F03-007-01")
  void everyRaisedErrorCodeIsAgreed() throws IOException {
    Set<String> agreed = new TreeSet<>();
    contract
        .at("/components/schemas/ErrorEnvelope/properties/error/properties/code/enum")
        .forEach(c -> agreed.add(c.asText()));
    Set<String> raised = new TreeSet<>();
    try (Stream<Path> files =
        Files.walk(Path.of("src/main/java/vn/edu/hust/dmhust/modules/student"))) {
      for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
        Matcher m = RAISED.matcher(Files.readString(file));
        while (m.find()) {
          raised.add(m.group(1));
        }
      }
    }
    assertThat(raised).isNotEmpty();
    // S1-F02 operations of the student module (profile submission) use the S1-F02 codes.
    Set<String> agreedEverywhere = new TreeSet<>(agreed);
    OpenApiContractSupport.loadYaml(json, IDENTITY_CONTRACT)
        .at("/components/schemas/ErrorEnvelope/properties/error/properties/code/enum")
        .forEach(c -> agreedEverywhere.add(c.asText()));
    assertThat(agreedEverywhere).containsAll(raised);
    Set<String> known = new TreeSet<>(raised);
    Arrays.stream(IdentityErrorCode.values()).forEach(c -> known.add(c.name()));
    known.addAll(List.of("FORBIDDEN", "NOT_FOUND", "VALIDATION_FAILED"));
    assertThat(known).as("every agreed code can be produced").containsAll(agreed);
  }
}
