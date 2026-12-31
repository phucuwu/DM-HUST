package vn.edu.hust.dmhust.modules.finance.application.payment;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.io.RandomAccessReadBuffer;
import org.apache.pdfbox.pdfparser.PDFParser;

/** Validates a submitted student receipt before any payment claim or its evidence is persisted. */
public final class PaymentClaimEvidenceValidator {
  public static final int MAX_BYTES = 5_242_880;
  private static final long MAX_IMAGE_PIXELS = 20_000_000L;
  private static final int IMAGE_SAMPLES = 64;
  private static final byte[] JPEG_SIGNATURE = {(byte) 0xff, (byte) 0xd8, (byte) 0xff};
  private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};
  private static final byte[] PDF_SIGNATURE = {'%', 'P', 'D', 'F', '-'};

  public enum Reason {
    INVALID_CONTENT,
    TOO_LARGE,
    UNSUPPORTED_MEDIA
  }

  public static final class Rejected extends RuntimeException {
    private final Reason reason;

    public Rejected(Reason reason) {
      super(reason.name());
      this.reason = reason;
    }

    public Reason reason() {
      return reason;
    }
  }

  // TRACE: US-S2-F16-003 AC-S2-F16-003-01 BR-S2-PAY-02
  public void validate(String declaredType, byte[] content) {
    if (content == null || content.length == 0) {
      throw new Rejected(Reason.INVALID_CONTENT);
    }
    if (content.length > MAX_BYTES) {
      throw new Rejected(Reason.TOO_LARGE);
    }
    String media = declaredType == null ? "" : declaredType.toLowerCase(Locale.ROOT);
    try {
      switch (media) {
        case "application/pdf" -> {
          requireSignature(content, PDF_SIGNATURE);
          validatePdf(content);
        }
        case "image/jpeg" -> {
          requireSignature(content, JPEG_SIGNATURE);
          validateImage(content, "JPEG");
        }
        case "image/png" -> {
          requireSignature(content, PNG_SIGNATURE);
          validateImage(content, "PNG");
        }
        default -> throw new Rejected(Reason.UNSUPPORTED_MEDIA);
      }
    } catch (IOException | IllegalArgumentException | IndexOutOfBoundsException failure) {
      throw new Rejected(Reason.INVALID_CONTENT);
    }
  }

  private static void requireSignature(byte[] content, byte[] signature) {
    if (content.length < signature.length
        || !Arrays.equals(content, 0, signature.length, signature, 0, signature.length)) {
      throw new Rejected(Reason.INVALID_CONTENT);
    }
  }

  private static void validatePdf(byte[] content) throws IOException {
    try (var bytes = new RandomAccessReadBuffer(content)) {
      var parser =
          new PDFParser(bytes) {
            @Override
            protected void prepareDecryption() throws IOException {
              // Reject encryption in the parsed trailer before invoking any security handler.
              if (document.getTrailer().containsKey(COSName.ENCRYPT)) {
                throw new IOException("Encrypted PDF evidence");
              }
            }
          };
      try (var document = parser.parse(false)) {
        if (document.isEncrypted() || document.getNumberOfPages() < 1) {
          throw new Rejected(Reason.INVALID_CONTENT);
        }
      }
    }
  }

  private static void validateImage(byte[] content, String format) throws IOException {
    var readers = ImageIO.getImageReadersByFormatName(format);
    if (!readers.hasNext()) {
      throw new IllegalStateException("Required image reader missing");
    }
    var reader = readers.next();
    try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(content))) {
      reader.setInput(input, true, true);
      // The JDK can partially decode a damaged image and emit only a warning.
      reader.addIIOReadWarningListener((source, warning) -> {
        throw new Rejected(Reason.INVALID_CONTENT);
      });
      int width = reader.getWidth(0);
      int height = reader.getHeight(0);
      // A small compressed receipt may expand dramatically during decoding.
      if (width <= 0 || height <= 0 || (long) width * height > MAX_IMAGE_PIXELS) {
        throw new Rejected(Reason.INVALID_CONTENT);
      }
      // The reader still decodes every row, but keeps fewer than 128 x 128 sampled pixels.
      var sampled = reader.getDefaultReadParam();
      sampled.setSourceSubsampling(samplingStep(width), samplingStep(height), 0, 0);
      if (reader.read(0, sampled) == null) {
        throw new Rejected(Reason.INVALID_CONTENT);
      }
    } finally {
      reader.dispose();
    }
  }

  /**
   * The step is always odd. The columns of an interlaced PNG pass are 1, 2, 4 or 8 pixels apart. An
   * even step can miss all columns of a pass, and the reader then skips its rows without checking.
   */
  private static int samplingStep(int length) {
    return (length / IMAGE_SAMPLES) | 1;
  }
}
