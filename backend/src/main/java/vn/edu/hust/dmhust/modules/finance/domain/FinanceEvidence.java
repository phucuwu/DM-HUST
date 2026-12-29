package vn.edu.hust.dmhust.modules.finance.domain;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Private bounded source value. Caller identity/permission must be established before creation. */
public final class FinanceEvidence {
  public static final int MAX_BYTES = 5242880;
  private static final Set<String> MEDIA_TYPES =
      Set.of("text/csv", "text/plain", "application/json");

  public enum Kind {
    READING_SOURCE,
    REPLACEMENT,
    ROLLOVER,
    CORRECTION
  }

  /**
   * Verified bounded UTF-8 bytes owned privately so upload handlers read and validate once without
   * exposing or re-cloning the backing array.
   */
  public static final class Content {
    private final byte[] bytes;
    private final String sha256;

    private Content(byte[] ownedBytes) {
      validateUtf8(ownedBytes);
      this.bytes = ownedBytes;
      this.sha256 = sha256Hex(ownedBytes);
    }

    public static Content read(InputStream input) {
      return read(input, -1L);
    }

    public static Content read(InputStream input, long contentLengthHint) {
      Objects.requireNonNull(input);
      if (contentLengthHint == 0 || contentLengthHint > MAX_BYTES) {
        throw new IllegalArgumentException("Invalid evidence size");
      }
      byte[] bytes;
      try {
        if (contentLengthHint > 0) {
          int expected = (int) contentLengthHint;
          bytes = new byte[expected];
          int offset = 0;
          while (offset < expected) {
            int read = input.read(bytes, offset, expected - offset);
            if (read < 0) break;
            offset += read;
          }
          if (offset == expected && input.read() != -1) {
            throw new IllegalArgumentException("Invalid evidence size");
          }
          if (offset == 0) {
            throw new IllegalArgumentException("Invalid evidence size");
          }
          if (offset < expected) {
            bytes = Arrays.copyOf(bytes, offset);
          }
        } else {
          bytes = input.readNBytes(MAX_BYTES + 1);
          if (bytes.length == 0 || bytes.length > MAX_BYTES) {
            throw new IllegalArgumentException("Invalid evidence size");
          }
        }
      } catch (IOException failure) {
        throw new UncheckedIOException("Cannot read evidence source", failure);
      }
      return new Content(bytes);
    }
  }

  private final UUID id;
  private final Kind kind;
  private final String mediaType;
  private final byte[] content;
  private final UUID actorId;
  private final Instant createdAt;
  private final String sha256;

  private FinanceEvidence(
      UUID id,
      Kind kind,
      String mediaType,
      byte[] ownedContent,
      String sha256,
      UUID actorId,
      Instant createdAt) {
    this.id = Objects.requireNonNull(id);
    this.kind = Objects.requireNonNull(kind);
    this.mediaType = Objects.requireNonNull(mediaType);
    this.actorId = Objects.requireNonNull(actorId);
    this.createdAt = Objects.requireNonNull(createdAt);
    if (ownedContent.length == 0
        || ownedContent.length > MAX_BYTES
        || !isAllowedMediaType(mediaType))
      throw new IllegalArgumentException("Invalid evidence size or media type");
    this.content = ownedContent;
    this.sha256 = sha256;
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02
  public static FinanceEvidence create(
      UUID id, Kind kind, String mediaType, byte[] content, UUID actorId, Instant createdAt) {
    Objects.requireNonNull(content);
    if (content.length == 0 || content.length > MAX_BYTES || !isAllowedMediaType(mediaType))
      throw new IllegalArgumentException("Invalid evidence size or media type");
    byte[] copy = content.clone();
    validateUtf8(copy);
    return new FinanceEvidence(id, kind, mediaType, copy, sha256Hex(copy), actorId, createdAt);
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-02
  public static FinanceEvidence create(
      UUID id, Kind kind, String mediaType, Content content, UUID actorId, Instant createdAt) {
    Objects.requireNonNull(content);
    return new FinanceEvidence(
        id, kind, mediaType, content.bytes, content.sha256, actorId, createdAt);
  }

  public static boolean isAllowedMediaType(String mediaType) {
    return mediaType != null && MEDIA_TYPES.contains(mediaType);
  }

  public static void validateUtf8(byte[] bytes) {
    Objects.requireNonNull(bytes);
    int i = 0;
    int len = bytes.length;
    while (i < len) {
      int b0 = bytes[i] & 0xFF;
      if (b0 < 0x80) {
        i++;
      } else if (b0 >= 0xC2 && b0 <= 0xDF) {
        if (i + 1 >= len || (bytes[i + 1] & 0xC0) != 0x80) {
          throw new IllegalArgumentException("Evidence must be UTF-8");
        }
        i += 2;
      } else if (b0 >= 0xE0 && b0 <= 0xEF) {
        if (i + 2 >= len) {
          throw new IllegalArgumentException("Evidence must be UTF-8");
        }
        int b1 = bytes[i + 1] & 0xFF;
        int b2 = bytes[i + 2] & 0xFF;
        if ((b1 & 0xC0) != 0x80
            || (b2 & 0xC0) != 0x80
            || (b0 == 0xE0 && b1 < 0xA0)
            || (b0 == 0xED && b1 > 0x9F)) {
          throw new IllegalArgumentException("Evidence must be UTF-8");
        }
        i += 3;
      } else if (b0 >= 0xF0 && b0 <= 0xF4) {
        if (i + 3 >= len) {
          throw new IllegalArgumentException("Evidence must be UTF-8");
        }
        int b1 = bytes[i + 1] & 0xFF;
        int b2 = bytes[i + 2] & 0xFF;
        int b3 = bytes[i + 3] & 0xFF;
        if ((b1 & 0xC0) != 0x80
            || (b2 & 0xC0) != 0x80
            || (b3 & 0xC0) != 0x80
            || (b0 == 0xF0 && b1 < 0x90)
            || (b0 == 0xF4 && b1 > 0x8F)) {
          throw new IllegalArgumentException("Evidence must be UTF-8");
        }
        i += 4;
      } else {
        throw new IllegalArgumentException("Evidence must be UTF-8");
      }
    }
  }

  public static String sha256Hex(byte[] bytes) {
    Objects.requireNonNull(bytes);
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 unavailable", e);
    }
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

  public InputStream openContent() {
    return new ByteArrayInputStream(content);
  }
}
