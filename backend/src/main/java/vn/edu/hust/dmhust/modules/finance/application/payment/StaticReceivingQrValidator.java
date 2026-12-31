package vn.edu.hust.dmhust.modules.finance.application.payment;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.WriterException;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.multi.qrcode.QRCodeMultiReader;
import com.google.zxing.qrcode.QRCodeWriter;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.finance.application.payment.PaymentClaimEvidenceValidator.Reason;
import vn.edu.hust.dmhust.modules.finance.application.payment.PaymentClaimEvidenceValidator.Rejected;

/**
 * Validates the static NAPAS account-transfer profile (NAPAS QR Switching v1.5.2, §§5.2 and 6.3.1).
 * MB publishes its domestic BIN, 970422, on mbbank.com.vn in its card fraud advisory.
 */
@Component
public final class StaticReceivingQrValidator {
  private static final long MAX_PIXELS = 20_000_000L;
  private static final int OUTPUT_SIZE = 320;
  private static final Set<String> ACCOUNT_FIELDS = Set.of("00", "01");
  private static final Set<String> NAPAS_FIELDS = Set.of("00", "01", "02");
  private static final Set<String> STATIC_FIELDS =
      Set.of("00", "01", "38", "52", "53", "58", "59", "60", "61", "63");

  // TRACE: US-S2-F16-002 AC-S2-F16-002-02 BR-S2-PAY-02
  public byte[] validate(
      String contentType, byte[] content, String bank, String accountNumber, String beneficiary) {
    String format =
        switch (contentType == null ? "" : contentType.toLowerCase(Locale.ROOT)) {
          case "image/jpeg" -> "JPEG";
          case "image/png" -> "PNG";
          default -> throw new Rejected(Reason.UNSUPPORTED_MEDIA);
        };
    if (content == null || content.length == 0) {
      throw invalid();
    }
    if (content.length > PaymentClaimEvidenceValidator.MAX_BYTES) {
      throw new Rejected(Reason.TOO_LARGE);
    }
    try {
      String payload = readSymbol(readImage(content, format));
      verifyPayload(payload, bank, accountNumber, beneficiary);
      return cleanPng(payload);
    } catch (IOException | ReaderException | IllegalArgumentException failure) {
      throw invalid();
    }
  }

  static LuminanceSource readImage(byte[] content, String format) throws IOException {
    try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(content))) {
      var readers = ImageIO.getImageReaders(input);
      if (!readers.hasNext()) {
        throw invalid();
      }
      var reader = readers.next();
      try {
        if (!format.equalsIgnoreCase(reader.getFormatName())) {
          throw invalid();
        }
        reader.setInput(input, true, true);
        reader.addIIOReadWarningListener((source, warning) -> {
          throw invalid();
        });
        int width = reader.getWidth(0);
        int height = reader.getHeight(0);
        if (width <= 0 || height <= 0 || (long) width * height > MAX_PIXELS) {
          throw invalid();
        }
        var pixels = new LuminanceRaster(pixelType(reader), width, height);
        var destination = reader.getDefaultReadParam();
        destination.setDestination(pixels.asImage());
        reader.read(0, destination);
        return pixels.luminance();
      } finally {
        reader.dispose();
      }
    }
  }

  private static ImageTypeSpecifier pixelType(ImageReader reader) throws IOException {
    try {
      var types = reader.getImageTypes(0);
      if (types.hasNext()) {
        return types.next();
      }
    } catch (IndexOutOfBoundsException damagedChunk) {
      // For a PNG with a colour table, the JDK reports some damage this way here. Its read method
      // reports the same damage as an IOException.
    }
    throw invalid();
  }

  private static String readSymbol(LuminanceSource luminance) throws ReaderException {
    var results =
        new QRCodeMultiReader()
            .decodeMultiple(
                new BinaryBitmap(new HybridBinarizer(luminance)),
                Map.of(DecodeHintType.TRY_HARDER, Boolean.TRUE));
    if (results.length != 1) {
      throw invalid();
    }
    return results[0].getText();
  }

  private static void verifyPayload(
      String payload, String bank, String accountNumber, String beneficiary) {
    // Data accepted by this profile is printable ASCII. TLV character and UTF-8 byte lengths agree.
    if (!payload.matches("[ -~]{8,1024}") || !payload.matches("(?s).*6304[0-9A-F]{4}$")) {
      throw invalid();
    }
    Map<String, String> root = fields(payload);
    if (!STATIC_FIELDS.containsAll(root.keySet())
        || !"01".equals(root.get("00"))
        || !"11".equals(root.get("01"))
        || !"704".equals(root.get("53"))
        || !"VN".equals(root.get("58"))
        || !checksumMatches(payload)) {
      throw invalid();
    }
    Map<String, String> napas = fields(root.get("38"));
    if (!NAPAS_FIELDS.equals(napas.keySet())
        || !"A000000727".equals(napas.get("00"))
        || !"QRIBFTTA".equals(napas.get("02"))) {
      throw invalid();
    }
    Map<String, String> destination = fields(napas.get("01"));
    if (!ACCOUNT_FIELDS.equals(destination.keySet())
        || !isMbBank(bank)
        || !"970422".equals(destination.get("00"))
        || !destination.get("01").matches("[A-Za-z0-9]{1,19}")
        || !destination.get("01").equals(accountNumber)
        || (root.containsKey("59") && !root.get("59").equalsIgnoreCase(beneficiary))) {
      throw invalid();
    }
  }

  private static Map<String, String> fields(String data) {
    if (data == null || data.isEmpty()) {
      throw invalid();
    }
    var values = new HashMap<String, String>();
    for (int offset = 0; offset < data.length(); ) {
      if (data.length() - offset < 4) {
        throw invalid();
      }
      String id = data.substring(offset, offset + 2);
      String length = data.substring(offset + 2, offset + 4);
      if (!id.matches("[0-9]{2}") || !length.matches("[0-9]{2}")) {
        throw invalid();
      }
      int end = offset + 4 + Integer.parseInt(length);
      if (end > data.length()
          || end == offset + 4
          || values.putIfAbsent(id, data.substring(offset + 4, end)) != null) {
        throw invalid();
      }
      offset = end;
    }
    return values;
  }

  private static boolean isMbBank(String bank) {
    return "MB Bank".equalsIgnoreCase(bank)
        || "MBBank".equalsIgnoreCase(bank)
        || "MB".equalsIgnoreCase(bank)
        || "970422".equals(bank);
  }

  private static boolean checksumMatches(String payload) {
    int checksum = 0xffff;
    int dataEnd = payload.length() - 4;
    for (byte value : payload.substring(0, dataEnd).getBytes(StandardCharsets.US_ASCII)) {
      checksum ^= (value & 0xff) << 8;
      for (int bit = 0; bit < 8; bit++) {
        checksum = ((checksum << 1) ^ ((checksum & 0x8000) == 0 ? 0 : 0x1021)) & 0xffff;
      }
    }
    return checksum == Integer.parseInt(payload.substring(dataEnd), 16);
  }

  private static byte[] cleanPng(String payload) throws IOException {
    try {
      var matrix =
          new QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, OUTPUT_SIZE, OUTPUT_SIZE);
      var image = new BufferedImage(OUTPUT_SIZE, OUTPUT_SIZE, BufferedImage.TYPE_BYTE_BINARY);
      for (int y = 0; y < OUTPUT_SIZE; y++) {
        for (int x = 0; x < OUTPUT_SIZE; x++) {
          image.setRGB(x, y, matrix.get(x, y) ? 0xff000000 : 0xffffffff);
        }
      }
      var buffer = new ByteArrayOutputStream();
      if (!ImageIO.write(image, "PNG", buffer)) {
        throw new IllegalStateException("PNG writer is unavailable");
      }
      return buffer.toByteArray();
    } catch (WriterException failure) {
      throw new IllegalStateException("Verified QR payload could not be rendered", failure);
    }
  }

  private static Rejected invalid() {
    return new Rejected(Reason.INVALID_CONTENT);
  }
}
