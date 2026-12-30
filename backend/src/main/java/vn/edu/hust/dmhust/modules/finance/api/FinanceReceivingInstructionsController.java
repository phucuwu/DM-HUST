package vn.edu.hust.dmhust.modules.finance.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.finance.application.payment.ManageReceivingInstructionsHandler;
import vn.edu.hust.dmhust.modules.finance.application.payment.ReadReceivingInstructionsHandler;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceivingInstructionWriteRepository.Sort;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReceivingInstructionWriteRepository.Version;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;

@RestController
public class FinanceReceivingInstructionsController {
  private static final String PATH = "/api/finance/receiving-instructions";
  private static final String DEFAULT_SORT = "effectiveFrom,desc";

  private final ReadReceivingInstructionsHandler reads;
  private final ManageReceivingInstructionsHandler changes;

  public FinanceReceivingInstructionsController(
      ReadReceivingInstructionsHandler reads, ManageReceivingInstructionsHandler changes) {
    this.reads = reads;
    this.changes = changes;
  }

  @Schema(
      name = "FinanceSetReceivingAccount",
      requiredProperties = {
        "requestId",
        "bank",
        "beneficiary",
        "accountNumber",
        "effectiveFrom",
        "reason",
        "expectedCurrentVersionId"
      },
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record SetAccount(
      @NotNull UUID requestId,
      @NotBlank @Schema(minLength = 1, maxLength = 255) String bank,
      @NotBlank String beneficiary,
      @NotBlank @Schema(minLength = 1, maxLength = 255) String accountNumber,
      @NotNull Instant effectiveFrom,
      @NotBlank @Schema(minLength = 1) String reason,
      @JsonProperty(required = true)
          @Schema(
              types = {"string", "null"},
              format = "uuid")
          UUID expectedCurrentVersionId) {}

  @JsonInclude(JsonInclude.Include.ALWAYS)
  @Schema(
      name = "FinanceReceivingAccountVersion",
      requiredProperties = {
        "id",
        "accountId",
        "bank",
        "beneficiary",
        "accountNumber",
        "effectiveFrom",
        "effectiveUntil",
        "reason"
      },
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record AccountVersion(
      UUID id,
      UUID accountId,
      String bank,
      String beneficiary,
      String accountNumber,
      Instant effectiveFrom,
      @Schema(
              types = {"string", "null"},
              format = "date-time")
          Instant effectiveUntil,
      @Schema(minLength = 1) String reason) {
    private static AccountVersion from(Version version) {
      return new AccountVersion(
          version.id(),
          version.accountId(),
          version.bank(),
          version.beneficiary(),
          version.accountNumber(),
          version.effectiveFrom(),
          version.effectiveUntil(),
          version.reason());
    }
  }

  @Schema(
      name = "FinanceReceivingAccountPage",
      requiredProperties = {"items", "page", "size", "totalElements", "totalPages"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record AccountPage(
      List<AccountVersion> items,
      @Schema(minimum = "0") int page,
      @Schema(minimum = "1", maximum = "100") int size,
      @Schema(minimum = "0") long totalElements,
      @Schema(minimum = "0") int totalPages) {
    public AccountPage {
      items = List.copyOf(items);
    }
  }

  @Schema(
      name = "FinanceReceivingAccountPageEnvelope",
      requiredProperties = {"success", "data", "message"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record AccountPageEnvelope(
      @Schema(allowableValues = {"true"}) boolean success,
      AccountPage data,
      @Schema(types = {"string", "null"}) String message) {}

  @Schema(
      name = "FinanceReceivingAccountEnvelope",
      requiredProperties = {"success", "data", "message"},
      additionalProperties = Schema.AdditionalPropertiesValue.FALSE)
  public record AccountEnvelope(
      @Schema(allowableValues = {"true"}) boolean success,
      AccountVersion data,
      @Schema(types = {"string", "null"}) String message) {}

  @Operation(operationId = "listInstructionHistory")
  @ApiResponses({
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Receiving instruction history page",
        content = @Content(schema = @Schema(implementation = AccountPageEnvelope.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "400",
        description = "Invalid query",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "401",
        description = "Authentication required",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "403",
        description = "Access forbidden",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "500",
        description = "Unexpected server error",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
  })
  // TRACE: US-S2-F16-002 AC-S2-F16-002-01 BR-AUTH-03 BR-AUTH-04
  @GetMapping(path = PATH, produces = MediaType.APPLICATION_JSON_VALUE)
  public ApiResponse<AccountPage> listInstructionHistory(
      @Parameter(schema = @Schema(type = "integer", minimum = "0", defaultValue = "0"))
          @RequestParam(defaultValue = "0")
          int page,
      @Parameter(
              schema =
                  @Schema(type = "integer", minimum = "1", maximum = "100", defaultValue = "20"))
          @RequestParam(defaultValue = "20")
          int size,
      @Parameter(
              schema =
                  @Schema(
                      defaultValue = DEFAULT_SORT,
                      allowableValues = {"effectiveFrom,asc", DEFAULT_SORT, "id,asc", "id,desc"}))
          @RequestParam(defaultValue = DEFAULT_SORT)
          String sort) {
    if (page < 0 || size < 1 || size > PageQuery.MAX_SIZE) {
      throw DomainException.validation(List.of());
    }
    Sort order =
        switch (sort) {
          case "effectiveFrom,asc" -> Sort.EFFECTIVE_ASC;
          case DEFAULT_SORT -> Sort.EFFECTIVE_DESC;
          case "id,asc" -> Sort.ID_ASC;
          case "id,desc" -> Sort.ID_DESC;
          default -> throw DomainException.validation(List.of());
        };
    var result = reads.history(page, size, order);
    return ApiResponse.ok(
        new AccountPage(
            result.items().stream().map(AccountVersion::from).toList(),
            result.page(),
            result.size(),
            result.totalElements(),
            result.totalPages()));
  }

  @Operation(
      operationId = "changeReceivingInstructions",
      parameters =
          @Parameter(
              name = "X-XSRF-TOKEN",
              in = ParameterIn.HEADER,
              required = true,
              description = "Raw value of XSRF-TOKEN cookie",
              schema = @Schema(type = "string")))
  @ApiResponses({
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "200",
        description = "Receiving instruction version or original command result",
        content = @Content(schema = @Schema(implementation = AccountEnvelope.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "400",
        description = "Invalid request",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "401",
        description = "Authentication required",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "403",
        description = "Access forbidden",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "409",
        description = "Version or replay conflict",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class))),
    @io.swagger.v3.oas.annotations.responses.ApiResponse(
        responseCode = "500",
        description = "Unexpected server error",
        content = @Content(schema = @Schema(implementation = ApiErrorResponse.class)))
  })
  // TRACE: US-S2-F16-002 AC-S2-F16-002-01 BR-AUTH-03 BR-AUTH-04
  @PostMapping(
      path = PATH,
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ApiResponse<AccountVersion> changeReceivingInstructions(
      @Valid @RequestBody SetAccount request) {
    return ApiResponse.ok(
        AccountVersion.from(
            changes.rotate(
                request.requestId(),
                request.bank(),
                request.beneficiary(),
                request.accountNumber(),
                request.effectiveFrom(),
                request.reason(),
                request.expectedCurrentVersionId())));
  }
}
