package vn.edu.hust.dmhust.modules.finance.application.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.LuminanceSource;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.qrcode.QRCodeWriter;
import com.sun.management.ThreadMXBean;
import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import vn.edu.hust.dmhust.modules.finance.application.payment.PaymentClaimEvidenceValidator.Reason;
import vn.edu.hust.dmhust.modules.finance.application.payment.PaymentClaimEvidenceValidator.Rejected;

class StaticReceivingQrValidatorTest {
  private static final String BANK = "MB Bank";
  private static final String ACCOUNT = "000123456789";
  private static final String BENEFICIARY = "TEST BENEFICIARY";
  private static final String PREFIX =
      "00020101021138560010A0000007270126000697042201120001234567890208QRIBFTTA53037045802VN";
  private static final String STATIC = PREFIX + "6304641A";

  private final StaticReceivingQrValidator validator = new StaticReceivingQrValidator();

  @Test
  @Tag("AC-S2-F16-002-02")
  @Tag("BR-S2-PAY-02")
  void acceptsOneStaticMbAccountAndRendersReusablePng() throws Exception {
    byte[] result = validator.validate("image/png", png(STATIC), BANK, ACCOUNT, BENEFICIARY);
    assertThat(validator.validate("image/png", result, BANK, ACCOUNT, BENEFICIARY))
        .isEqualTo(result);
    byte[] named = png(PREFIX + "5916TEST BENEFICIARY6304EE41");
    assertThat(validator.validate("image/png", named, BANK, ACCOUNT, BENEFICIARY)).isNotEmpty();
  }

  @Test
  @Tag("AC-S2-F16-002-02")
  @Tag("BR-S2-PAY-02")
  void rejectsWrongDestinationBeneficiaryAndCorruptedChecksum() throws Exception {
    assertRejected(
        "image/png", png(STATIC), BANK, "123456789", BENEFICIARY, Reason.INVALID_CONTENT);
    assertRejected(
        "image/png", png(STATIC), "Other bank", ACCOUNT, BENEFICIARY, Reason.INVALID_CONTENT);
    assertRejected(
        "image/png",
        png(PREFIX + "5916TEST BENEFICIARY6304EE41"),
        BANK,
        ACCOUNT,
        "OTHER BENEFICIARY",
        Reason.INVALID_CONTENT);
    assertRejected(
        "image/png", png(PREFIX + "6304641B"), BANK, ACCOUNT, BENEFICIARY, Reason.INVALID_CONTENT);
  }

  @Test
  @Tag("AC-S2-F16-002-02")
  @Tag("BR-S2-PAY-02")
  void rejectsPrefilledFieldsAndWrongMedia() throws Exception {
    for (String payload :
        new String[] {PREFIX + "5405250006304C286", PREFIX + "62140810INSERT REF63041509"}) {
      assertRejected("image/png", png(payload), BANK, ACCOUNT, BENEFICIARY, Reason.INVALID_CONTENT);
    }
    assertRejected("image/jpeg", png(STATIC), BANK, ACCOUNT, BENEFICIARY, Reason.INVALID_CONTENT);
    assertRejected(
        "application/pdf", png(STATIC), BANK, ACCOUNT, BENEFICIARY, Reason.UNSUPPORTED_MEDIA);
    assertRejected(
        "image/png",
        new byte[PaymentClaimEvidenceValidator.MAX_BYTES + 1],
        BANK,
        ACCOUNT,
        BENEFICIARY,
        Reason.TOO_LARGE);
  }

  /** Other brightness values could change which codes the validator accepts. */
  @Test
  @Tag("AC-S2-F16-002-02")
  @Tag("BR-S2-PAY-02")
  void keepsTheBrightnessOfEveryPixelForEveryPictureType() throws Exception {
    var pictures = new ArrayList<BufferedImage>();
    for (int type :
        new int[] {
          BufferedImage.TYPE_INT_RGB,
          BufferedImage.TYPE_4BYTE_ABGR,
          BufferedImage.TYPE_BYTE_GRAY,
          BufferedImage.TYPE_USHORT_GRAY,
          BufferedImage.TYPE_BYTE_BINARY,
          BufferedImage.TYPE_BYTE_INDEXED
        }) {
      pictures.add(noise(new BufferedImage(61, 47, type)));
    }
    var deepColour =
        new ComponentColorModel(
            ColorSpace.getInstance(ColorSpace.CS_sRGB),
            true,
            false,
            Transparency.TRANSLUCENT,
            DataBuffer.TYPE_USHORT);
    pictures.add(
        noise(
            new BufferedImage(
                deepColour, deepColour.createCompatibleWritableRaster(61, 47), false, null)));
    for (var picture : pictures) {
      for (boolean progressive : new boolean[] {false, true}) {
        assertSameBrightness("PNG", encode("PNG", picture, progressive));
      }
    }
    for (int type : new int[] {BufferedImage.TYPE_3BYTE_BGR, BufferedImage.TYPE_BYTE_GRAY}) {
      var picture = noise(new BufferedImage(61, 47, type));
      assertSameBrightness("JPEG", encode("JPEG", picture, false));
      assertSameBrightness("JPEG", encode("JPEG", picture, true));
    }
  }

  @Test
  @Tag("AC-S2-F16-002-02")
  @Tag("BR-S2-PAY-02")
  void readsPhonePhotosWithoutHoldingThePicture() throws Exception {
    int width = 4000;
    int height = 3000;
    var photo = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
    for (String format : List.of("JPEG", "PNG")) {
      byte[] content = encode(format, photo, false);
      LuminanceSource first = StaticReceivingQrValidator.readImage(content, format);
      assertThat(first.getMatrix()).hasSize(width * height);
      var threads = (ThreadMXBean) ManagementFactory.getThreadMXBean();
      long before = threads.getCurrentThreadAllocatedBytes();
      StaticReceivingQrValidator.readImage(content, format);
      // The picture and its colours take at least seven bytes for each pixel.
      assertThat(threads.getCurrentThreadAllocatedBytes() - before)
          .as(format)
          .isLessThan(5L * width * height);
    }
  }

  @Test
  @Tag("AC-S2-F16-002-02")
  @Tag("BR-S2-PAY-02")
  void rejectsTwoCodesNoCodeAndDamagedPictures() throws Exception {
    var one = ImageIO.read(new ByteArrayInputStream(png(STATIC)));
    var two = new BufferedImage(600, 300, BufferedImage.TYPE_INT_RGB);
    two.createGraphics().drawImage(one, 0, 0, null);
    two.createGraphics().drawImage(one, 300, 0, null);
    var none = new BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB);
    for (var picture : List.of(two, none)) {
      assertRejected(
          "image/png",
          encode("PNG", picture, false),
          BANK,
          ACCOUNT,
          BENEFICIARY,
          Reason.INVALID_CONTENT);
    }
    var photo = new BufferedImage(300, 300, BufferedImage.TYPE_INT_RGB);
    photo.createGraphics().drawImage(one, 0, 0, null);
    for (String format : List.of("JPEG", "PNG")) {
      String type = "image/" + format.toLowerCase(Locale.ROOT);
      byte[] whole = encode(format, photo, false);
      assertThat(validator.validate(type, whole, BANK, ACCOUNT, BENEFICIARY)).isNotEmpty();
      byte[] cut = Arrays.copyOf(whole, whole.length * 9 / 10);
      assertRejected(type, cut, BANK, ACCOUNT, BENEFICIARY, Reason.INVALID_CONTENT);
    }
  }

  @Test
  @Tag("AC-S2-F16-002-02")
  @Tag("BR-S2-PAY-02")
  void rejectsAColourTablePngWithDamagedChunkNames() throws Exception {
    var indexed = new BufferedImage(300, 300, BufferedImage.TYPE_BYTE_INDEXED);
    var code = ImageIO.read(new ByteArrayInputStream(png(STATIC)));
    indexed.createGraphics().drawImage(code, 0, 0, null);
    byte[] content = encode("PNG", indexed, false);
    assertThat(validator.validate("image/png", content, BANK, ACCOUNT, BENEFICIARY)).isNotEmpty();
    for (String chunk : List.of("PLTE", "IDAT")) {
      int name = new String(content, StandardCharsets.ISO_8859_1).indexOf(chunk);
      assertThat(name).isPositive();
      for (int letter = 0; letter < 4; letter++) {
        byte[] damaged = content.clone();
        damaged[name + letter] ^= 1;
        assertRejected("image/png", damaged, BANK, ACCOUNT, BENEFICIARY, Reason.INVALID_CONTENT);
      }
    }
  }

  private static void assertSameBrightness(String format, byte[] content) throws Exception {
    var picture = ImageIO.read(new ByteArrayInputStream(content));
    int width = picture.getWidth();
    int height = picture.getHeight();
    int[] colours = picture.getRGB(0, 0, width, height, null, 0, width);
    assertThat(StaticReceivingQrValidator.readImage(content, format).getMatrix())
        .as("%s of %s", format, picture)
        .isEqualTo(new RGBLuminanceSource(width, height, colours).getMatrix());
  }

  private static BufferedImage noise(BufferedImage image) {
    var random = new Random(16);
    for (int y = 0; y < image.getHeight(); y++) {
      for (int x = 0; x < image.getWidth(); x++) {
        image.setRGB(x, y, random.nextInt());
      }
    }
    return image;
  }

  private static byte[] encode(String format, BufferedImage image, boolean progressive)
      throws IOException {
    var writer = ImageIO.getImageWritersByFormatName(format).next();
    var bytes = new ByteArrayOutputStream();
    try (var output = new MemoryCacheImageOutputStream(bytes)) {
      var settings = writer.getDefaultWriteParam();
      if (progressive) {
        settings.setProgressiveMode(ImageWriteParam.MODE_DEFAULT);
      }
      writer.setOutput(output);
      writer.write(null, new IIOImage(image, null, null), settings);
    } finally {
      writer.dispose();
    }
    return bytes.toByteArray();
  }

  private void assertRejected(
      String mime, byte[] content, String bank, String account, String beneficiary, Reason reason) {
    assertThatThrownBy(() -> validator.validate(mime, content, bank, account, beneficiary))
        .isInstanceOfSatisfying(
            Rejected.class, failure -> assertThat(failure.reason()).isEqualTo(reason));
  }

  private static byte[] png(String contents) throws Exception {
    int size = 300;
    var matrix = new QRCodeWriter().encode(contents, BarcodeFormat.QR_CODE, size, size);
    var image = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_BINARY);
    for (int y = 0; y < size; y++) {
      for (int x = 0; x < size; x++) {
        image.setRGB(x, y, matrix.get(x, y) ? 0xff000000 : 0xffffffff);
      }
    }
    var buffer = new ByteArrayOutputStream();
    ImageIO.write(image, "PNG", buffer);
    return buffer.toByteArray();
  }
}
