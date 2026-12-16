import java.awt.Transparency;
import java.awt.color.ColorSpace;
import java.awt.color.ICC_ColorSpace;
import java.awt.color.ICC_Profile;
import java.awt.image.*;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;

/** Escritor de TIFF CMYK de 8 bits con un perfil ICC incrustado (el perfil lo pone quien llama: no va en el repo). */
public final class TiffCmyk {
    /** {@code tintas[k][j·w+i]} en [0, 1] para C, M, Y, K; 0 = sin tinta. */
    public static void escribe(float[][] tintas, int w, int h, File perfil, File destino) throws IOException {
        final ICC_Profile icc;
        try (FileInputStream in = new FileInputStream(perfil)) { icc = ICC_Profile.getInstance(in); }
        if (icc.getColorSpaceType() != ColorSpace.TYPE_CMYK) throw new IOException("el perfil no es CMYK: " + perfil);
        ComponentColorModel cm = new ComponentColorModel(new ICC_ColorSpace(icc), false, false, Transparency.OPAQUE, DataBuffer.TYPE_BYTE);
        WritableRaster r = Raster.createInterleavedRaster(DataBuffer.TYPE_BYTE, w, h, 4, null);
        byte[] datos = ((DataBufferByte) r.getDataBuffer()).getData();
        for (int p = 0; p < w * h; p++)
            for (int k = 0; k < 4; k++) datos[p * 4 + k] = (byte) Math.round(Math.max(0, Math.min(1, tintas[k][p])) * 255);
        BufferedImage im = new BufferedImage(cm, r, false, null);
        ImageWriter wr = ImageIO.getImageWritersByFormatName("tiff").next();
        ImageWriteParam pr = wr.getDefaultWriteParam();
        pr.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        pr.setCompressionType("LZW");
        try (ImageOutputStream os = ImageIO.createImageOutputStream(destino)) {
            wr.setOutput(os);
            wr.write(null, new IIOImage(im, null, null), pr);
        } finally { wr.dispose(); }
    }
}
