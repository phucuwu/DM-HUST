package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import java.sql.Timestamp;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceRequest;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.RequestWriteRepository;

@Repository
public class RequestWriteRepositoryAdapter implements RequestWriteRepository {
  private static final String KEY =
      "actor_id=:actor AND operation=:operation AND resource_key=:resource AND request_id=:request";
  private final NamedParameterJdbcOperations jdbc;
  private final ObjectReader reader;

  private record Cached(String digest, String response) {}

  public RequestWriteRepositoryAdapter(NamedParameterJdbcOperations jdbc, ObjectMapper json) {
    this.jdbc = jdbc;
    reader =
        json.readerFor(JsonNode.class)
            .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
            .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-05
  @Override
  public Optional<String> claim(FinanceRequest request) {
    requireWriteTransaction();
    var p = parameters(request);
    int inserted =
        jdbc.update(
            """
            INSERT INTO finance_request(actor_id,operation,resource_key,request_id,payload_sha256,response_json,created_at)
            VALUES (:actor,:operation,:resource,:request,:digest,CAST('null' AS jsonb),:created)
            ON CONFLICT(actor_id,operation,resource_key,request_id) DO NOTHING
            """,
            p);
    if (inserted == 1) return Optional.empty();
    var rows =
        jdbc.query(
            "SELECT payload_sha256,CAST(response_json AS text) AS response FROM finance_request WHERE "
                + KEY
                + " FOR UPDATE",
            p,
            (rs, row) -> new Cached(rs.getString("payload_sha256"), rs.getString("response")));
    if (rows.size() != 1) throw new IllegalStateException("Missing Finance request after guard");
    var saved = rows.getFirst();
    if (!request.payloadSha256().equals(saved.digest()))
      throw new IllegalArgumentException("IDEMPOTENCY_CONFLICT");
    if (saved.response().equals("null"))
      throw new IllegalStateException("Finance request already claimed in this transaction");
    validateResponse(saved.response());
    return Optional.of(saved.response());
  }

  // TRACE: US-S2-F15-006 AC-S2-F15-006-05
  @Override
  public void complete(FinanceRequest request, String responseJson) {
    requireWriteTransaction();
    validateResponse(responseJson);
    var p = parameters(request).addValue("response", responseJson);
    int changed =
        jdbc.update(
            "UPDATE finance_request SET response_json=CAST(:response AS jsonb) WHERE "
                + KEY
                + " AND payload_sha256=:digest AND response_json=CAST('null' AS jsonb)",
            p);
    if (changed != 1)
      throw new IllegalStateException("Finance request is absent or already completed");
  }

  private void validateResponse(String response) {
    try {
      JsonNode value = reader.readValue(response);
      if (value == null || !value.isObject())
        throw new IllegalArgumentException("Completed response must be an object");
    } catch (JacksonException malformed) {
      throw new IllegalArgumentException("Invalid completed Finance response", malformed);
    }
  }

  private MapSqlParameterSource parameters(FinanceRequest request) {
    return new MapSqlParameterSource()
        .addValue("actor", request.actor())
        .addValue("operation", request.operation())
        .addValue("resource", request.resourceKey())
        .addValue("request", request.requestId())
        .addValue("digest", request.payloadSha256())
        .addValue("created", Timestamp.from(request.createdAt()));
  }

  private void requireWriteTransaction() {
    if (!TransactionSynchronizationManager.isActualTransactionActive()
        || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
      throw new IllegalStateException(
          "Finance request requires the caller's read-write transaction");
  }
}
