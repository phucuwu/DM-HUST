package vn.edu.hust.dmhust.modules.finance.application.input;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;
import vn.edu.hust.dmhust.platform.error.*;

/** Byte-bounded UTF-8 transport only; callers must admit the actor before opening input. */
public final class FinanceJsonBody {
  private FinanceJsonBody() {}

  @FunctionalInterface
  public interface Body {
    InputStream open() throws IOException;
  }

  // TRACE: US-S2-F15-002 AC-S2-F15-002-01 AC-S2-F15-002-02
  public static String read(Body source) {
    byte[] bytes;
    try (var body = Objects.requireNonNull(source.open())) {
      bytes = body.readNBytes(5242881);
    } catch (IOException failure) {
      throw new UncheckedIOException("Cannot read Finance JSON request", failure);
    }
    if (bytes.length == 0 || bytes.length > 5242880) throw invalid();
    try {
      return StandardCharsets.UTF_8
          .newDecoder()
          .onMalformedInput(CodingErrorAction.REPORT)
          .onUnmappableCharacter(CodingErrorAction.REPORT)
          .decode(ByteBuffer.wrap(bytes))
          .toString();
    } catch (CharacterCodingException malformed) {
      throw invalid();
    }
  }

  private static DomainException invalid() {
    return DomainException.validation(
        List.of(
            new ValidationError(
                "body", "INVALID", "JSON body must be valid UTF-8 and at most 5 MiB.")));
  }
}
