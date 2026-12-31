package vn.edu.hust.dmhust.modules.finance.application.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.management.ThreadMXBean;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.finance.application.payment.PaymentClaimEvidenceValidator.Reason;
import vn.edu.hust.dmhust.modules.finance.application.payment.PaymentClaimEvidenceValidator.Rejected;

class PaymentClaimEvidenceValidatorTest {
  private final PaymentClaimEvidenceValidator validator = new PaymentClaimEvidenceValidator();

  @Test
  @Tag("AC-S2-F16-003-01")
  @Tag("BR-S2-PAY-02")
  void acceptsReadableJpegPngAndUnencryptedPdf() throws IOException {
    validator.validate("image/jpeg", image("JPEG"));
    validator.validate("image/png", image("PNG"));
    validator.validate("application/pdf", pdf(null));
  }

  @Test
  @Tag("AC-S2-F16-003-01")
  @Tag("BR-S2-PAY-02")
  void rejectsMislabeledOversizeAndUnreadableEvidence() throws IOException {
    assertRejected("image/jpeg", image("PNG"), Reason.INVALID_CONTENT);
    assertRejected("image/gif", image("PNG"), Reason.UNSUPPORTED_MEDIA);
    assertRejected(
        "image/png", new byte[PaymentClaimEvidenceValidator.MAX_BYTES + 1], Reason.TOO_LARGE);
    assertRejected(
        "application/pdf",
        "%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII),
        Reason.INVALID_CONTENT);
    assertRejected(
        "image/jpeg", new byte[] {(byte) 0xff, (byte) 0xd8, (byte) 0xff}, Reason.INVALID_CONTENT);
  }

  @Test
  @Tag("AC-S2-F16-003-01")
  @Tag("BR-S2-PAY-02")
  void rejectsPdfEncryptionWithAndWithoutAnOpenPassword() throws IOException {
    assertRejected("application/pdf", pdf("synthetic-password"), Reason.INVALID_CONTENT);
    assertRejected("application/pdf", pdf(""), Reason.INVALID_CONTENT);
  }

  @Test
  @Tag("AC-S2-F16-003-01")
  @Tag("BR-S2-PAY-02")
  void enforcesDecodedImageLimitIndependentlyOfFileSize() throws IOException {
    var atLimit = image("PNG", new BufferedImage(5000, 4000, BufferedImage.TYPE_BYTE_BINARY));
    var overLimit = image("PNG", new BufferedImage(5001, 4000, BufferedImage.TYPE_BYTE_BINARY));
    assertThat(atLimit.length).isLessThan(PaymentClaimEvidenceValidator.MAX_BYTES);
    assertThat(overLimit.length).isLessThan(PaymentClaimEvidenceValidator.MAX_BYTES);
    validator.validate("image/png", atLimit);
    assertRejected("image/png", overLimit, Reason.INVALID_CONTENT);
  }

  @Test
  @Tag("AC-S2-F16-003-01")
  @Tag("BR-S2-PAY-02")
  void acceptsProgressiveInterlacedGreyAndNarrowPictures() throws IOException {
    var photo = noise(300, 200, BufferedImage.TYPE_INT_RGB);
    validator.validate("image/jpeg", progressive("JPEG", photo));
    validator.validate("image/png", progressive("PNG", photo));
    validator.validate("image/jpeg", image("JPEG", noise(300, 200, BufferedImage.TYPE_BYTE_GRAY)));
    validator.validate("image/png", image("PNG", noise(300, 200, BufferedImage.TYPE_USHORT_GRAY)));
    validator.validate("image/png", image("PNG", noise(300, 200, BufferedImage.TYPE_BYTE_INDEXED)));
    validator.validate("image/png", progressive("PNG", noise(1, 500, BufferedImage.TYPE_INT_RGB)));
    validator.validate("image/jpeg", image("JPEG", noise(500, 1, BufferedImage.TYPE_INT_RGB)));
  }

  /** The check decodes the picture to find damage. It must not hold all the pixels to do so. */
  @Test
  @Tag("AC-S2-F16-003-01")
  @Tag("BR-S2-PAY-02")
  void checksPhonePhotosWithoutHoldingEveryPixel() throws IOException {
    int width = 4000;
    int height = 3000;
    var photo = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    for (String format : List.of("JPEG", "PNG")) {
      byte[] content = image(format, photo);
      String type = "image/" + format.toLowerCase(Locale.ROOT);
      validator.validate(type, content);
      var threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
      long before = threads.getCurrentThreadAllocatedBytes();
      validator.validate(type, content);
      // The decoded picture takes at least three bytes for each pixel.
      assertThat(threads.getCurrentThreadAllocatedBytes() - before)
          .as(format)
          .isLessThan((long) width * height);
    }
  }

  @Test
  @Tag("AC-S2-F16-003-01")
  @Tag("BR-S2-PAY-02")
  void rejectsPicturesCutShortNearTheEnd() throws IOException {
    var photo = noise(300, 200, BufferedImage.TYPE_INT_RGB);
    for (byte[] jpeg : List.of(image("JPEG", photo), progressive("JPEG", photo))) {
      validator.validate("image/jpeg", jpeg);
      assertRejected(
          "image/jpeg", Arrays.copyOf(jpeg, jpeg.length * 99 / 100), Reason.INVALID_CONTENT);
    }
    for (byte[] png : List.of(image("PNG", photo), progressive("PNG", photo))) {
      validator.validate("image/png", png);
      assertRejected(
          "image/png", Arrays.copyOf(png, png.length * 99 / 100), Reason.INVALID_CONTENT);
    }
  }

  /** The widths are ones where an even sampling step misses all columns of some passes. */
  @Test
  @Tag("AC-S2-F16-003-01")
  @Tag("BR-S2-PAY-02")
  void rejectsDamageInTheLastRowOfEveryInterlacePass() throws IOException {
    for (int width : new int[] {5, 64, 128, 256, 512}) {
      validator.validate("image/png", interlacedGrey(width, 40, -1));
      for (int pass = 0; pass < 7; pass++) {
        assertRejected("image/png", interlacedGrey(width, 40, pass), Reason.INVALID_CONTENT);
      }
    }
  }

  private void assertRejected(String type, byte[] content, Reason reason) {
    assertThatThrownBy(() -> validator.validate(type, content))
        .isInstanceOfSatisfying(
            Rejected.class, rejection -> assertThat(rejection.reason()).isEqualTo(reason));
  }

  private static byte[] image(String format) throws IOException {
    return image(format, new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB));
  }

  private static byte[] image(String format, BufferedImage image) throws IOException {
    var bytes = new ByteArrayOutputStream();
    assertThat(ImageIO.write(image, format, bytes)).isTrue();
    return bytes.toByteArray();
  }

  private static BufferedImage noise(int width, int height, int type) {
    var image = new BufferedImage(width, height, type);
    var random = new Random(16);
    for (int y = 0; y < height; y++) {
      for (int x = 0; x < width; x++) {
        image.setRGB(x, y, random.nextInt());
      }
    }
    return image;
  }

  private static byte[] progressive(String format, BufferedImage image) throws IOException {
    var writer = ImageIO.getImageWritersByFormatName(format).next();
    var bytes = new ByteArrayOutputStream();
    try (var output = new MemoryCacheImageOutputStream(bytes)) {
      var settings = writer.getDefaultWriteParam();
      settings.setProgressiveMode(ImageWriteParam.MODE_DEFAULT);
      writer.setOutput(output);
      writer.write(null, new IIOImage(image, null, null), settings);
    } finally {
      writer.dispose();
    }
    return bytes.toByteArray();
  }

  /** An 8-bit grey Adam7 PNG. The last row of the damaged pass names a filter PNG does not have. */
  private static byte[] interlacedGrey(int width, int height, int damagedPass) throws IOException {
    int[][] passes = {
      {0, 0, 8, 8},
      {4, 0, 8, 8},
      {0, 4, 4, 8},
      {2, 0, 4, 4},
      {0, 2, 2, 4},
      {1, 0, 2, 2},
      {0, 1, 1, 2}
    };
    var compressed = new ByteArrayOutputStream();
    try (var rows = new DeflaterOutputStream(compressed)) {
      for (int pass = 0; pass < passes.length; pass++) {
        int[] grid = passes[pass];
        int columns = Math.ceilDiv(width - grid[0], grid[2]);
        for (int y = grid[1]; y < height; y += grid[3]) {
          boolean last = y + grid[3] >= height;
          rows.write(pass == damagedPass && last ? 9 : 0);
          rows.write(new byte[columns]);
        }
      }
    }
    var png = new ByteArrayOutputStream();
    png.write(new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'});
    var header = ByteBuffer.allocate(13).putInt(width).putInt(height);
    chunk(png, "IHDR", header.put(new byte[] {8, 0, 0, 0, 1}).array());
    chunk(png, "IDAT", compressed.toByteArray());
    chunk(png, "IEND", new byte[0]);
    return png.toByteArray();
  }

  private static void chunk(ByteArrayOutputStream png, String name, byte[] data)
      throws IOException {
    var body = ByteBuffer.allocate(4 + data.length);
    body.put(name.getBytes(StandardCharsets.US_ASCII)).put(data);
    var checksum = new CRC32();
    checksum.update(body.array());
    var output = new DataOutputStream(png);
    output.writeInt(data.length);
    output.write(body.array());
    output.writeInt((int) checksum.getValue());
  }

  private static byte[] pdf(String password) throws IOException {
    try (var document = new PDDocument()) {
      document.addPage(new PDPage());
      if (password != null) {
        var policy =
            new StandardProtectionPolicy("synthetic-owner", password, new AccessPermission());
        policy.setEncryptionKeyLength(128);
        document.protect(policy);
      }
      var bytes = new ByteArrayOutputStream();
      document.save(bytes);
      return bytes.toByteArray();
    }
  }
}
