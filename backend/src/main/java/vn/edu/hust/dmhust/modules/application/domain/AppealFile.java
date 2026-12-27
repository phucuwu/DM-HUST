package vn.edu.hust.dmhust.modules.application.domain;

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
 * the leading bytes, not by the name or the declared type.
 */
public record AppealFile(UUID id, String contentType, byte[] content, String sha256) {

  public static final int MAX_FILES = 5;
  public static final int MAX_BYTES = 5 * 1024 * 1024;

  private static final byte[] PDF = {'%', 'P', 'D', 'F', '-'};
  private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
  private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

  public AppealFile {
    content = content.clone();
  }

  @Override
  public byte[] content() {
    return content.clone();
  }

  /** The files of one appeal; none is fine. A single bad one refuses them all. */
  // TRACE: US-S2-F13-008 AC-S2-F13-008-02
  public static List<AppealFile> all(List<byte[]> contents) {
    requireCount(contents.size());
    return contents.stream().map(AppealFile::of).toList();
  }

  public static void requireCount(int files) {
    if (files > MAX_FILES) {
      throw invalid("TOO_MANY", "At most 5 files.");
    }
  }

  private static AppealFile of(byte[] content) {
    if (content.length == 0) {
      throw invalid("REQUIRED", "A file is empty.");
    }
    if (content.length > MAX_BYTES) {
      throw invalid("TOO_LARGE", "A file is larger than 5 MB.");
    }
    return new AppealFile(UUID.randomUUID(), type(content), content, sha256(content));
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

  private static String sha256(byte[] content) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  private static DomainException invalid(String code, String message) {
    return DomainException.validation(List.of(new ValidationError("files", code, message)));
  }
}
