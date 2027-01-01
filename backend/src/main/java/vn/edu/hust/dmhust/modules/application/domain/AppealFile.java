package vn.edu.hust.dmhust.modules.application.domain;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * A file sent with an appeal, stored with it and never changed (008-02). The type is recognized by
 * the leading bytes, not by the name or the declared type. This describes the file and does not
 * hold its bytes, because the files of one appeal can be 25 MB together.
 */
public record AppealFile(UUID id, String contentType, int sizeBytes, String sha256, Source source) {

  /** Opens the file from its first byte: once to check it, once to store it. */
  @FunctionalInterface
  public interface Source {
    InputStream open() throws IOException;
  }

  public static final int MAX_FILES = 5;
  public static final int MAX_BYTES = 5 * 1024 * 1024;

  private static final byte[] PDF = {'%', 'P', 'D', 'F', '-'};
  private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
  private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

  /** The files of one appeal; none is fine. A single bad one refuses them all. */
  // TRACE: US-S2-F13-008 AC-S2-F13-008-02
  public static List<AppealFile> all(List<Source> contents) {
    requireCount(contents.size());
    return contents.stream().map(AppealFile::of).toList();
  }

  public static void requireCount(int files) {
    if (files > MAX_FILES) {
      throw invalid("TOO_MANY", "At most 5 files.");
    }
  }

  private static AppealFile of(Source source) {
    MessageDigest digest = digest();
    byte[] head;
    int size;
    try (InputStream in = source.open()) {
      head = in.readNBytes(PNG.length);
      digest.update(head);
      size = head.length;
      byte[] block = new byte[8192];
      for (int n = in.read(block); n >= 0 && size <= MAX_BYTES; n = in.read(block)) {
        digest.update(block, 0, n);
        size += n;
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    if (size == 0) {
      throw invalid("REQUIRED", "A file is empty.");
    }
    if (size > MAX_BYTES) {
      throw invalid("TOO_LARGE", "A file is larger than 5 MB.");
    }
    String sha256 = HexFormat.of().formatHex(digest.digest());
    return new AppealFile(UUID.randomUUID(), type(head), size, sha256, source);
  }

  private static String type(byte[] content) {
    if (startsWith(content, PDF)) {
      return "application/pdf";
    }
    if (startsWith(content, JPEG)) {
      return "image/jpeg";
    }
    if (startsWith(content, PNG)) {
      return "image/png";
    }
    throw invalid("UNSUPPORTED_TYPE", "A file is not a PDF, JPEG or PNG.");
  }

  private static boolean startsWith(byte[] content, byte[] magic) {
    return content.length >= magic.length
        && Arrays.equals(content, 0, magic.length, magic, 0, magic.length);
  }

  /** The digest whose hex form is {@link #sha256}. */
  public static MessageDigest digest() {
    try {
      return MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  private static DomainException invalid(String code, String message) {
    return DomainException.validation(List.of(new ValidationError("files", code, message)));
  }
}
