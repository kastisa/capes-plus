package pl.capes;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

public class CapeLibrary {
    public static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("capes");
    public static final List<Cape> CAPES = new ArrayList<>();
    public static Cape selected;
    private static int counter;

    public static class Cape {
        public final Path file;
        public final Identifier id;
        public final DynamicTexture texture;

        Cape(Path file, NativeImage img) {
            this.file = file;
            this.id = Identifier.fromNamespaceAndPath("capes", "cape_" + counter++);
            this.texture = new DynamicTexture(() -> "cape", img);
            Minecraft.getInstance().getTextureManager().register(id, texture);
        }

        public String name() {
            return file.getFileName().toString().replaceAll("\\.png$", "");
        }

        /** Rozmiar jednego "piksela peleryny" w teksturze. */
        public int scale() {
            return texture.getPixels().getWidth() / 64;
        }

        public int get(int col, int row) {
            int s = scale();
            return texture.getPixels().getPixel((1 + col) * s + s / 2, (1 + row) * s + s / 2);
        }

        public void paint(int col, int row, int argb) {
            int s = scale();
            NativeImage img = texture.getPixels();
            rect(img, (1 + col) * s, (1 + row) * s, s, s, argb);   // tył gracza
            rect(img, (12 + col) * s, (1 + row) * s, s, s, argb);  // wnętrze
            int y0 = 2 * s + row * 20 * s / 16, y1 = 2 * s + (row + 1) * 20 * s / 16;
            rect(img, (24 + col) * s, y0, s, y1 - y0, argb);       // elytra
            texture.upload();
        }

        public void save() {
            try {
                texture.getPixels().writeToFile(file);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private static void rect(NativeImage img, int x, int y, int w, int h, int argb) {
        for (int i = x; i < x + w; i++)
            for (int j = y; j < y + h; j++) img.setPixel(i, j, argb);
    }

    public static ClientAsset.Texture selectedAsset() {
        return selected == null ? null : new ClientAsset.ResourceTexture(selected.id, selected.id);
    }

    public static void load() {
        try {
            boolean first = !Files.exists(DIR);
            Files.createDirectories(DIR);
            if (first) {
                create("czerwona", (c, r) -> (r / 2) % 2 == 0 ? 0xFFB02E26 : 0xFF8A1F1A);
                create("tecza", (c, r) -> new int[]{0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047,
                        0xFF1E88E5, 0xFF3949AB, 0xFF8E24AA, 0xFFEC407A}[r / 2]);
                create("szachownica", (c, r) -> (c + r) % 2 == 0 ? 0xFF111111 : 0xFFEEEEEE);
                create("kosmos", (c, r) -> (c * 7 + r * 13) % 17 == 0 ? 0xFFFFFFFF : 0xFF14123A);
            }
            try (DirectoryStream<Path> files = Files.newDirectoryStream(DIR, "*.png")) {
                for (Path p : files) add(p);
            }
            CAPES.sort(Comparator.comparing(Cape::name));
            Path sel = DIR.resolve("selected.txt");
            if (Files.exists(sel)) {
                String name = Files.readString(sel).trim();
                CAPES.stream().filter(c -> c.name().equals(name)).findFirst().ifPresent(c -> selected = c);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void select(Cape cape) {
        selected = cape;
        try {
            Files.writeString(DIR.resolve("selected.txt"), cape == null ? "" : cape.name());
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private interface Pattern {
        int color(int col, int row);
    }

    private static Cape create(String name, Pattern pattern) {
        Cape cape = new Cape(freeName(name), new NativeImage(64, 32, true));
        for (int c = 0; c < 10; c++)
            for (int r = 0; r < 16; r++) cape.paint(c, r, pattern.color(c, r));
        cape.save();
        return cape;
    }

    public static Cape createBlank() {
        Cape cape = create("nowa", (c, r) -> 0xFFFFFFFF);
        CAPES.add(cape);
        return cape;
    }

    private static Path freeName(String base) {
        Path p = DIR.resolve(base + ".png");
        for (int i = 2; Files.exists(p); i++) p = DIR.resolve(base + "_" + i + ".png");
        return p;
    }

    private static Cape add(Path p) {
        try {
            BufferedImage src = ImageIO.read(p.toFile());
            if (src == null) return null;
            Cape cape = new Cape(p, convert(src));
            CAPES.add(cape);
            return cape;
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    /** Gotowa tekstura peleryny (2:1) zostaje jak jest, zwykłe zdjęcie jest przycinane i skalowane. */
    private static NativeImage convert(BufferedImage src) {
        int w = src.getWidth(), h = src.getHeight();
        if (w == h * 2 && w % 64 == 0 && w <= 2048) {
            NativeImage img = new NativeImage(w, h, true);
            for (int x = 0; x < w; x++)
                for (int y = 0; y < h; y++) img.setPixel(x, y, src.getRGB(x, y));
            return img;
        }
        NativeImage img = new NativeImage(512, 256, true);
        int cw = Math.max(1, Math.min(w, h * 10 / 16)), ch = Math.max(1, Math.min(h, w * 16 / 10));
        int ox = (w - cw) / 2, oy = (h - ch) / 2;
        int[][] areas = {{8, 8, 80, 128}, {96, 8, 80, 128}, {192, 16, 80, 160}};
        for (int[] a : areas)
            for (int x = 0; x < a[2]; x++)
                for (int y = 0; y < a[3]; y++)
                    img.setPixel(a[0] + x, a[1] + y, src.getRGB(ox + x * cw / a[2], oy + y * ch / a[3]));
        return img;
    }

    public static Cape importFile(Path source) {
        try {
            BufferedImage src = ImageIO.read(source.toFile());
            if (src == null) return null;
            String base = source.getFileName().toString().replaceAll("\\.[^.]+$", "");
            Path target = freeName(base);
            try (NativeImage img = convert(src)) {
                img.writeToFile(target);
            }
            return add(target);
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    public static void delete(Cape cape) {
        try {
            Files.deleteIfExists(cape.file);
        } catch (IOException e) {
            e.printStackTrace();
            return;
        }
        if (cape == selected) select(null);
        CAPES.remove(cape);
        Minecraft.getInstance().getTextureManager().release(cape.id);
    }
}
