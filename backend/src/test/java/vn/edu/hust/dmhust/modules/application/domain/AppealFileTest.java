package vn.edu.hust.dmhust.modules.application.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/** S2-F13 T121: the checks on files sent with an appeal, read a block at a time. */
class AppealFileTest {

  private static final byte[] PDF = "%PDF-1.4 don".getBytes(StandardCharsets.US_ASCII);
  private static final byte[] TEXT = "plain text".getBytes(StandardCharsets.US_ASCII);

  @Test
  @Tag("AC-S2-F13-008-02")
  void aFileIsDescribedByItsLeadingBytesItsSizeAndItsHash() throws Exception {
    byte[] png = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    byte[] full = Arrays.copyOf(PDF, AppealFile.MAX_BYTES);
    full[full.length - 1] = 7;

    List<byte[]> contents = List.of(png, jpeg, "%PDF-".getBytes(StandardCharsets.US_ASCII), full);
    List<AppealFile> files = AppealFile.all(contents.stream().map(AppealFileTest::of).toList());

    assertThat(files)
        .extracting(AppealFile::contentType)
        .containsExactly("image/png", "image/jpeg", "application/pdf", "application/pdf");
    for (int i = 0; i < files.size(); i++) {
      byte[] content = contents.get(i);
      assertThat(files.get(i).sizeBytes()).isEqualTo(content.length);
      assertThat(files.get(i).sha256())
          .isEqualTo(
              HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content)));
    }
  }

  @Test
  @Tag("AC-S2-F13-008-02")
  void theFirstBadFileDecidesTheErrorAndSizeComesBeforeType() {
    byte[] over = Arrays.copyOf(PDF, AppealFile.MAX_BYTES + 1);
    byte[] overText = Arrays.copyOf(TEXT, AppealFile.MAX_BYTES + 1);
    byte[] empty = {};
    byte[] shorterThanAnySignature = {'%', 'P'};

    assertThat(refusal(empty)).isEqualTo("REQUIRED");
    assertThat(refusal(over)).isEqualTo("TOO_LARGE");
    assertThat(refusal(overText)).isEqualTo("TOO_LARGE");
    assertThat(refusal(TEXT)).isEqualTo("UNSUPPORTED_TYPE");
    assertThat(refusal(shorterThanAnySignature)).isEqualTo("UNSUPPORTED_TYPE");
    assertThat(refusal(PDF, TEXT, empty, over)).isEqualTo("UNSUPPORTED_TYPE");
    assertThat(refusal(PDF, over, TEXT, empty)).isEqualTo("TOO_LARGE");
    assertThat(refusal(empty, TEXT, over)).isEqualTo("REQUIRED");
    assertThat(refusal(Collections.nCopies(6, empty).toArray(byte[][]::new))).isEqualTo("TOO_MANY");
  }

  @Test
  @Tag("AC-S2-F13-008-02")
  void everyOpenedFileIsClosedAlsoWhenItIsRefusedOrCannotBeRead() {
    AtomicInteger open = new AtomicInteger();

    AppealFile.all(List.of(counted(PDF, open, false)));
    assertThat(open).hasValue(0);
    assertThatThrownBy(() -> AppealFile.all(List.of(counted(TEXT, open, false))))
        .isInstanceOf(DomainException.class);
    assertThat(open).hasValue(0);
    assertThatThrownBy(() -> AppealFile.all(List.of(counted(PDF, open, true))))
        .isInstanceOf(UncheckedIOException.class);
    assertThat(open).hasValue(0);
  }

  private static String refusal(byte[]... contents) {
    List<AppealFile.Source> sources = Arrays.stream(contents).map(AppealFileTest::of).toList();
    try {
      AppealFile.all(sources);
    } catch (DomainException e) {
      assertThat(e.details()).extracting(ValidationError::field).containsExactly("files");
      return e.details().get(0).code();
    }
    throw new AssertionError("accepted");
  }

  private static AppealFile.Source of(byte[] content) {
    return () -> new ByteArrayInputStream(content);
  }

  private static AppealFile.Source counted(byte[] content, AtomicInteger open, boolean broken) {
    return () -> {
      open.incrementAndGet();
      return new ByteArrayInputStream(content) {
        @Override
        public synchronized int read(byte[] b, int off, int len) {
          // An InputStream may return fewer bytes than asked for.
          return super.read(b, off, Math.min(len, 3));
        }

        @Override
        public byte[] readNBytes(int len) throws IOException {
          if (broken) {
            throw new IOException("disk");
          }
          return super.readNBytes(len);
        }

        @Override
        public void close() {
          open.decrementAndGet();
        }
      };
    };
  }
}
