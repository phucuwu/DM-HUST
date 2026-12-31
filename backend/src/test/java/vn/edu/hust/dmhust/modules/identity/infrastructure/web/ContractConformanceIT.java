package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.support.OpenApiContractSupport;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * T090: the OpenAPI document the service generates matches {@code
 * specs/002-identity-session/contracts/identity-api.yaml} for the identity and student operations:
 * the same operations (method and path) with the same operation ids, response status codes,
 * request-body fields/requiredness, response data schemas, path parameters, and SD-06 error codes.
 */
@AutoConfigureMockMvc
@ActiveProfiles("local")
class ContractConformanceIT extends PostgresIT {

  private static final Path CONTRACT =
      OpenApiContractSupport.repoPath(
          "specs", "002-identity-session", "contracts", "identity-api.yaml");
  private static final Path STUDENT_CONTRACT =
      OpenApiContractSupport.repoPath(
          "specs", "003-student-accounts", "contracts", "student-api.yaml");
  private static final Path OCCUPANCY_CONTRACT =
      OpenApiContractSupport.repoPath(
          "specs", "005-occupancy-read-access", "contracts", "occupancy-api.yaml");
  // Housing routes, S2-F12 building access (N-10, N-11) included, are specified in their own
  // markdown contracts (specs/004-housing, specs/012-s2-account-administration/contracts).
  private static final List<String> OTHER_FEATURE_PREFIXES =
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
          // S2-F14: specs/014-s2-allocation-residency/contracts/accommodation-api.yaml
          "/api/me/room-assignments",
          "/api/me/residency-events",
          "/api/me/cancellation-requests",
          "/api/allocation-candidates",
          "/api/room-assignments",
          "/api/cancellation-requests",
          "/api/clearance",
          "/api/no-show-review",
          "/api/overstay-conflicts",
          "/api/enrollment-review",
          "/api/residency-events",
          // S2-F12 slice S7: specs/012-s2-account-administration/contracts/http-api.md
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

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;

  private JsonNode contract;
  private JsonNode generated;

  @BeforeEach
  void documents() throws Exception {
    contract = OpenApiContractSupport.loadYaml(json, CONTRACT);
    // The packaged service also publishes the independently owned occupancy contract.
    JsonNode dashboard = OpenApiContractSupport.loadYaml(json, OCCUPANCY_CONTRACT);
    ((ObjectNode) contract.get("paths")).setAll((ObjectNode) dashboard.get("paths"));
    JsonNode fullDocs = OpenApiContractSupport.fetchApiDocs(mvc, json);
    JsonNode student = OpenApiContractSupport.loadYaml(json, STUDENT_CONTRACT);
    Set<String> studentPaths = new TreeSet<>();
    student.get("paths").propertyNames().forEach(studentPaths::add);
    generated =
        OpenApiContractSupport.retainPaths(
            fullDocs,
            path ->
                OTHER_FEATURE_PREFIXES.stream().noneMatch(path::startsWith)
                    && !path.equals("/api/me/invoices")
                    && !path.equals("/api/me/invoices/{id}")
                    && !path.equals("/api/me/payment-actions/{actionId}/invoices")
                    && !path.equals("/api/me/adjustments/{adjustmentId}/invoice")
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
                    && !studentPaths.contains(path));
  }

  @Test
  void theSameOperationsWithTheSameIds() {
    assertThat(OpenApiContractSupport.operations(generated))
        .isEqualTo(OpenApiContractSupport.operations(contract));
  }

  @Test
  void theSameResponseStatusCodes() {
    assertThat(OpenApiContractSupport.responseCodes(generated))
        .isEqualTo(OpenApiContractSupport.responseCodes(contract));
  }

  @Test
  void theSameRequestBodyFieldsAndRequiredness() {
    assertThat(OpenApiContractSupport.requestFields(generated))
        .isEqualTo(OpenApiContractSupport.requestFields(contract));

    Map<String, Set<String>> expectedRequired =
        OpenApiContractSupport.requestRequiredFields(contract);
    Map<String, Set<String>> actualRequired =
        OpenApiContractSupport.requestRequiredFields(generated);
    for (String opKey :
        List.of(
            "POST /api/auth/register",
            "POST /api/auth/login",
            "POST /api/me/password",
            "POST /api/student-profiles/{accountId}/approve",
            "POST /api/student-profiles/{accountId}/reject",
            "PUT /api/me/student-profile")) {
      assertThat(actualRequired.get(opKey))
          .as(opKey + " required fields")
          .isEqualTo(expectedRequired.get(opKey));
    }
  }

  @Test
  void theSamePathParametersAndEnvelopeSchema() {
    Map<String, Map<String, String>> expectedParams =
        OpenApiContractSupport.queryAndPathParameters(contract);
    Map<String, Map<String, String>> actualParams =
        OpenApiContractSupport.queryAndPathParameters(generated);
    for (String opKey :
        List.of(
            "POST /api/student-profiles/{accountId}/approve",
            "POST /api/student-profiles/{accountId}/reject",
            "POST /api/accounts/{accountId}/password-reset")) {
      assertThat(actualParams.get(opKey)).isEqualTo(expectedParams.get(opKey));
    }
    assertThat(generated.at("/components/schemas/ApiResponse/properties").propertyNames())
        .contains("success", "data", "message");
  }

  @Test
  void theSameErrorCodes() {
    JsonNode codes =
        contract.at("/components/schemas/ErrorEnvelope/properties/error/properties/code/enum");
    Set<String> expected = new TreeSet<>();
    codes.forEach(c -> expected.add(c.asText()));
    Set<String> actual = new TreeSet<>();
    Arrays.stream(IdentityErrorCode.values()).forEach(c -> actual.add(c.name()));
    assertThat(actual).isEqualTo(expected);
  }
}
