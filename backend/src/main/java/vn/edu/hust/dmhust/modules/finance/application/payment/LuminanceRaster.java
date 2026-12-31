package vn.edu.hust.dmhust.modules.finance.application.payment;

import com.google.zxing.GrayscaleLuminanceSource;
import com.google.zxing.LuminanceSource;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.awt.image.WritableRaster;
import javax.imageio.ImageTypeSpecifier;

/**
 * A destination for an image reader that keeps one brightness byte for each pixel instead of the
 * picture. The JDK converts the colours on a single row of the picture's own type, so the values
 * equal those of {@code BufferedImage#getRGB} followed by ZXing's {@code RGBLuminanceSource}.
 *
 * <p>The JDK readers write whole rows (JPEG) or single pixels (PNG). Any other write fails, because
 * the data buffer behind this raster holds only one pixel.
 */
final class LuminanceRaster extends WritableRaster {
  private final BufferedImage row;
  private final int[] rowColours;
  private final byte[] brightness;
  private Object pixel;

  LuminanceRaster(ImageTypeSpecifier type, int width, int height) {
    super(
        type.getSampleModel(width, height),
        type.getSampleModel(1, 1).createDataBuffer(),
        new Point());
    row = type.createBufferedImage(width, 1);
    rowColours = new int[width];
    brightness = new byte[Math.multiplyExact(width, height)];
  }

  BufferedImage asImage() {
    var colours = row.getColorModel();
    return new BufferedImage(colours, this, colours.isAlphaPremultiplied(), null);
  }

  LuminanceSource luminance() {
    return new GrayscaleLuminanceSource(width, height, brightness);
  }

  @Override
  public void setRect(int x, int y, Raster source) {
    if (x != 0 || source.getWidth() != width || source.getHeight() != 1) {
      throw new IllegalStateException("The image reader did not write one whole row");
    }
    row.getRaster().setRect(-source.getMinX(), -source.getMinY(), source);
    row.getRGB(0, 0, width, 1, rowColours, 0, width);
    int start = (y + source.getMinY()) * width;
    for (int column = 0; column < width; column++) {
      brightness[start + column] = brightness(rowColours[column]);
    }
  }

  @Override
  public void setPixel(int x, int y, int[] samples) {
    var raster = row.getRaster();
    raster.setPixel(x, 0, samples);
    pixel = raster.getDataElements(x, 0, pixel);
    brightness[y * width + x] = brightness(row.getColorModel().getRGB(pixel));
  }

  /** ZXing's own weights. Different ones could change which codes it finds. */
  private static byte brightness(int colour) {
    int red = (colour >> 16) & 0xff;
    int twiceGreen = (colour >> 7) & 0x1fe;
    int blue = colour & 0xff;
    return (byte) ((red + twiceGreen + blue) / 4);
  }
}
