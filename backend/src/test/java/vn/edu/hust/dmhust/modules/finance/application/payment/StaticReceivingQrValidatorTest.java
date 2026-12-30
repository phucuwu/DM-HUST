package vn.edu.hust.dmhust.modules.finance.application.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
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
