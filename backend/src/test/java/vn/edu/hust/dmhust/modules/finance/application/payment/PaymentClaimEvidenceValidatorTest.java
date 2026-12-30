package vn.edu.hust.dmhust.modules.finance.application.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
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
