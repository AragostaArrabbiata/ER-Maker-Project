package com.ermaker.ui;

import com.ermaker.layout.LayoutEngine;
import com.ermaker.layout.NodeLayout;
import com.ermaker.layout.Palette;
import com.ermaker.model.Project;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.SnapshotParameters;
import javafx.scene.paint.Color;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Esportazione PNG / JPG del diagramma (sfondo bianco con griglia, come l'originale). */
public final class ImageExporter {
    private ImageExporter() {}

    /** Lato massimo in pixel della tela: oltre si riduce la scala per non superare i limiti della GPU. */
    private static final double MAX_SIDE = 4096;

    public static void export(Project p, String emptyLabel, Path file, boolean jpg) throws IOException {
        BufferedImage img = render(p, emptyLabel);
        if (img == null) throw new IOException("empty");
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        if (jpg) {
            BufferedImage rgb = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = rgb.createGraphics();
            g.setColor(java.awt.Color.WHITE);
            g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
            g.drawImage(img, 0, 0, null);
            g.dispose();
            writeJpeg(rgb, file, 0.95f);
        } else {
            if (!ImageIO.write(img, "png", file.toFile())) throw new IOException("PNG writer non disponibile");
        }
    }

    private static BufferedImage render(Project p, String emptyLabel) {
        Map<String, NodeLayout> layouts = LayoutEngine.layoutAll(p, FxTextMeasurer.INSTANCE, emptyLabel);
        double[] b = LayoutEngine.bounds(p, layouts, 40);
        if (b == null) return null;
        double w = b[2] - b[0], h = b[3] - b[1];
        double scale = Math.min(2.0, MAX_SIDE / Math.max(w, h));
        int pw = Math.max(1, (int) Math.ceil(w * scale)), ph = Math.max(1, (int) Math.ceil(h * scale));

        Canvas canvas = new Canvas(pw, ph);
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setFill(Color.WHITE);
        gc.fillRect(0, 0, pw, ph);
        gc.save();
        gc.scale(scale, scale);
        gc.translate(-b[0], -b[1]);

        // griglia a punti ogni 24 px
        gc.setFill(Color.web("#9ca3af", 0.6));
        for (double gx = Math.floor(b[0] / 24) * 24; gx <= b[2]; gx += 24) {
            for (double gy = Math.floor(b[1] / 24) * 24; gy <= b[3]; gy += 24) {
                gc.fillRect(gx - 1, gy - 1, 2, 2);
            }
        }

        DiagramPainter.Options o = new DiagramPainter.Options();
        o.emptyLabel = emptyLabel;
        o.shadows = false;
        DiagramPainter.paint(gc, p, layouts, Palette.LIGHT, FxTextMeasurer.INSTANCE, o);
        gc.restore();

        SnapshotParameters sp = new SnapshotParameters();
        sp.setFill(Color.WHITE);
        WritableImage snap = canvas.snapshot(sp, null);
        int sw = (int) snap.getWidth(), sh = (int) snap.getHeight();
        int[] buf = new int[sw * sh];
        snap.getPixelReader().getPixels(0, 0, sw, sh, PixelFormat.getIntArgbInstance(), buf, 0, sw);
        BufferedImage out = new BufferedImage(sw, sh, BufferedImage.TYPE_INT_ARGB);
        out.setRGB(0, 0, sw, sh, buf, 0, sw);
        return out;
    }

    private static void writeJpeg(BufferedImage img, Path file, float quality) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        try (ImageOutputStream out = ImageIO.createImageOutputStream(file.toFile())) {
            writer.setOutput(out);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(quality);
            writer.write(null, new IIOImage(img, null, null), param);
        } finally {
            writer.dispose();
        }
    }
}
