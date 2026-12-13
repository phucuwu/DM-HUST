package vn.edu.hust.dmhust.modules.finance.domain;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;
import vn.edu.hust.dmhust.modules.finance.domain.ReadingBatchPolicy.SourceRow;

/**
 * Canonical v1 request identity for owned import commands, independent of transport JSON spelling.
 */
public final class ReadingImportRequestIdentity {
  private ReadingImportRequestIdentity() {}

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02
  public static FinanceRequest csvStage(
      UUID actor, UUID request, UUID source, UUID parent, Instant at) {
    return stage(actor, request, source, parent, null, at);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02
  public static FinanceRequest manualStage(
      UUID actor, UUID request, UUID source, UUID parent, List<SourceRow> rows, Instant at) {
    var input = List.copyOf(rows);
    if (input.isEmpty() || input.size() > 500)
      throw new IllegalArgumentException("Invalid manual row count");
    return stage(actor, request, source, parent, input, at);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02
  public static FinanceRequest accept(
      UUID actor, UUID request, UUID id, long revision, Instant at) {
    if (revision < 0) throw new IllegalArgumentException("Invalid expected import revision");
    var digest = digest();
    add(digest, "ACCEPT");
    add(digest, Objects.requireNonNull(id).toString());
    add(digest, Long.toString(revision));
    return new FinanceRequest(
        actor, "READING_IMPORT_ACCEPT_V1", id.toString(), request, hex(digest), at);
  }

  private static FinanceRequest stage(
      UUID actor, UUID request, UUID source, UUID parent, List<SourceRow> rows, Instant at) {
    var digest = digest();
    add(digest, rows == null ? "CSV" : "MANUAL");
    add(digest, Objects.requireNonNull(source).toString());
    add(digest, parent == null ? "-" : parent.toString());
    add(digest, Integer.toString(rows == null ? 0 : rows.size()));
    if (rows != null)
      for (var row : rows) {
        var reading = row.reading();
        if (!Set.of("m3", "kWh").contains(reading.unit())
            || reading.observedAt().getNano() % 1000 != 0)
          throw new IllegalArgumentException("Invalid typed manual row");
        add(digest, reading.meterId().toString());
        add(digest, reading.observedAt().toString());
        add(digest, reading.value().stripTrailingZeros().toPlainString());
        add(digest, reading.unit());
        add(digest, row.evidenceReference().toString());
      }
    return new FinanceRequest(
        actor, "READING_IMPORT_STAGE_V1", "imports", request, hex(digest), at);
  }

  private static MessageDigest digest() {
    try {
      var digest = MessageDigest.getInstance("SHA-256");
      add(digest, "F15-IMPORT-REQUEST:v1");
      return digest;
    } catch (NoSuchAlgorithmException unavailable) {
      throw new IllegalStateException("SHA-256 unavailable", unavailable);
    }
  }

  private static void add(MessageDigest digest, String value) {
    var bytes = value.getBytes(StandardCharsets.UTF_8);
    digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
    digest.update(bytes);
  }

  private static String hex(MessageDigest digest) {
    return HexFormat.of().formatHex(digest.digest());
  }
}
