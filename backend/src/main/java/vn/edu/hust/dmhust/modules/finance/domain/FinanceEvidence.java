package vn.edu.hust.dmhust.modules.finance.domain;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Private bounded source value. Caller identity/permission must be established before creation. */
public final class FinanceEvidence {
  public enum Kind {
    READING_SOURCE,
    REPLACEMENT,
    ROLLOVER,
    CORRECTION
  }

  private final UUID id;
  private final Kind kind;
  private final String mediaType;
  private final byte[] content;
  private final UUID actorId;
  private final Instant createdAt;
  private final String sha256;

  private FinanceEvidence(
      UUID id, Kind kind, String mediaType, byte[] content, UUID actorId, Instant createdAt) {
    this.id = Objects.requireNonNull(id);
    this.kind = Objects.requireNonNull(kind);
    this.mediaType = Objects.requireNonNull(mediaType);
    this.actorId = Objects.requireNonNull(actorId);
    this.createdAt = Objects.requireNonNull(createdAt);
    Objects.requireNonNull(content);
    if (content.length == 0
        || content.length > 5242880
        || !Set.of("text/csv", "text/plain", "application/json").contains(mediaType))
      throw new IllegalArgumentException("Invalid evidence size or media type");
    this.content = content.clone();
    try {
      StandardCharsets.UTF_8
          .newDecoder()
          .onMalformedInput(CodingErrorAction.REPORT)
          .onUnmappableCharacter(CodingErrorAction.REPORT)
          .decode(ByteBuffer.wrap(this.content));
    } catch (CharacterCodingException e) {
      throw new IllegalArgumentException("Evidence must be UTF-8", e);
    }
    try {
      this.sha256 =
          HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(this.content));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 unavailable", e);
    }
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02
  public static FinanceEvidence create(
      UUID id, Kind kind, String mediaType, byte[] content, UUID actorId, Instant createdAt) {
    return new FinanceEvidence(id, kind, mediaType, content, actorId, createdAt);
  }

  public UUID id() {
    return id;
  }

  public Kind kind() {
    return kind;
  }

  public String mediaType() {
    return mediaType;
  }

  public UUID actorId() {
    return actorId;
  }

  public Instant createdAt() {
    return createdAt;
  }

  public int sizeBytes() {
    return content.length;
  }

  public String sha256() {
    return sha256;
  }

  public byte[] content() {
    return content.clone();
  }
}
