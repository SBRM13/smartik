package net.customemblems;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.stream.Stream;

public final class CustomEmblems {
    public static final int BUILT_IN_COUNT = 16; // 0 = none, 1..15 = built-in
    public static final int MAX_DIM = 128;
    public static final int ALPHA_CUTOFF = 16;

    // Exact door geometry verified from pico/Client$Render.doors(...)
    private static final float DOOR_X = 0.7895f;
    private static final float DOOR_CENTER_Y = 0.624f;
    private static final float DOOR_CENTER_Z = -0.03125f;
    private static final float DOOR_HALF = 0.286f;

    private static final Path CONFIG_FILE = FabricLoader.getInstance()
            .getConfigDir().resolve("benefactor_panto_emblems.txt");
    private static final Path DEFAULT_DIR = FabricLoader.getInstance()
            .getConfigDir().resolve("benefactor_panto").resolve("emblems");
    private static final Identifier WHITE_TEX = Identifier.of("pico", "white.png");

    private static Path selectedDir = DEFAULT_DIR;
    private static String[] builtInNames = null;
    private static final List<PixelEmblem> customEntries = new ArrayList<>();
    private static final List<String> rejectedFiles = new ArrayList<>();
    private static boolean initialized = false;
    private static int revision = 0;

    public record PixelRun(int y, int xStart, int xEnd, int argb) {}

    public record PixelEmblem(
            String fileName,
            String displayName,
            int width,
            int height,
            PixelRun[] runs
    ) {}

    private CustomEmblems() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        loadConfig();
        ensureDefaultDir();
        reload();
    }

    public static int getRevision() {
        return revision;
    }

    public static int getTotalCount() {
        init();
        return BUILT_IN_COUNT + customEntries.size();
    }

    public static boolean isCustom(int index) {
        init();
        return index >= BUILT_IN_COUNT && (index - BUILT_IN_COUNT) < customEntries.size();
    }

    public static String[] buildMergedNames(String[] current) {
        init();
        if (builtInNames == null) {
            builtInNames = Arrays.copyOf(current, Math.min(BUILT_IN_COUNT, current.length));
        }
        String[] merged = new String[BUILT_IN_COUNT + customEntries.size()];
        System.arraycopy(builtInNames, 0, merged, 0, builtInNames.length);
        for (int i = 0; i < customEntries.size(); i++) {
            merged[BUILT_IN_COUNT + i] = "[+] " + customEntries.get(i).displayName();
        }
        return merged;
    }

    public static String getStatusHint() {
        init();
        String base = "[F] Папка  [R] Обновить  [O] Открыть";
        if (!rejectedFiles.isEmpty()) {
            return base + "  (пропущено >128x128: " + rejectedFiles.size() + ")";
        }
        return base;
    }

    public static void drawPixelArt(int emblemIndex, MatrixStack.Entry entry, VertexConsumerProvider provider, int light) {
        init();
        int customIdx = emblemIndex - BUILT_IN_COUNT;
        if (customIdx < 0 || customIdx >= customEntries.size()) return;
        PixelEmblem emblem = customEntries.get(customIdx);
        if (emblem.runs().length == 0) return;

        VertexConsumer vc = provider.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE_TEX));
        int w = emblem.width();
        int h = emblem.height();
        int maxDim = Math.max(w, h);
        float scaleU = (float) w / maxDim;
        float scaleV = (float) h / maxDim;
        float padU = (1.0f - scaleU) * 0.5f;
        float padV = (1.0f - scaleV) * 0.5f;

        for (int side = -1; side <= 1; side += 2) {
            float x = side * DOOR_X;
            for (PixelRun run : emblem.runs()) {
                float u0 = padU + ((float) run.xStart() / w) * scaleU;
                float u1 = padU + ((float) run.xEnd() / w) * scaleU;
                float v0 = padV + ((float) run.y() / h) * scaleV;
                float v1 = padV + ((float) (run.y() + 1) / h) * scaleV;

                float yTop = DOOR_CENTER_Y + (1.0f - 2.0f * v0) * DOOR_HALF;
                float yBot = DOOR_CENTER_Y + (1.0f - 2.0f * v1) * DOOR_HALF;
                float z0 = DOOR_CENTER_Z + side * (1.0f - 2.0f * u0) * DOOR_HALF;
                float z1 = DOOR_CENTER_Z + side * (1.0f - 2.0f * u1) * DOOR_HALF;

                int argb = run.argb();
                vc.vertex(entry, x, yTop, z0).color(argb).texture(0f, 0f)
                        .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry, side, 0f, 0f);
                vc.vertex(entry, x, yTop, z1).color(argb).texture(1f, 0f)
                        .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry, side, 0f, 0f);
                vc.vertex(entry, x, yBot, z1).color(argb).texture(1f, 1f)
                        .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry, side, 0f, 0f);
                vc.vertex(entry, x, yBot, z0).color(argb).texture(0f, 1f)
                        .overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry, side, 0f, 0f);
            }
        }
    }

    public static boolean chooseFolderDialog() {
        init();
        try {
            String picked = TinyFileDialogs.tinyfd_selectFolderDialog(
                    "Выберите папку с эмблемами (до 128x128)", selectedDir.toAbsolutePath().toString());
            if (picked != null && !picked.isBlank()) {
                Path newDir = Path.of(picked.trim());
                if (Files.isDirectory(newDir)) {
                    selectedDir = newDir;
                    saveConfig();
                    reload();
                    return true;
                }
            }
        } catch (Throwable t) {
            openFolder();
        }
        return false;
    }

    public static void openFolder() {
        init();
        try {
            Files.createDirectories(selectedDir);
            Util.getOperatingSystem().open(selectedDir.toFile());
        } catch (Throwable ignored) {}
    }

    public static void reload() {
        customEntries.clear();
        rejectedFiles.clear();
        revision++;

        if (!Files.isDirectory(selectedDir)) return;

        List<Path> files = new ArrayList<>();
        try (Stream<Path> stream = Files.list(selectedDir)) {
            stream.filter(Files::isRegularFile)
                  .filter(CustomEmblems::isSupportedImage)
                  .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)))
                  .forEach(files::add);
        } catch (IOException e) {
            return;
        }

        for (Path file : files) {
            String fileName = file.getFileName().toString();
            try {
                BufferedImage img = ImageIO.read(file.toFile());
                if (img == null || img.getWidth() <= 0 || img.getHeight() <= 0) {
                    rejectedFiles.add(fileName);
                    continue;
                }
                int w = img.getWidth();
                int h = img.getHeight();
                if (w > MAX_DIM || h > MAX_DIM) {
                    rejectedFiles.add(fileName + " (" + w + "x" + h + ")");
                    continue;
                }

                List<PixelRun> runs = new ArrayList<>();
                for (int y = 0; y < h; y++) {
                    int x = 0;
                    while (x < w) {
                        int argb = img.getRGB(x, y);
                        if (((argb >>> 24) & 0xFF) < ALPHA_CUTOFF) {
                            x++;
                            continue;
                        }
                        int startX = x++;
                        while (x < w) {
                            int next = img.getRGB(x, y);
                            if (((next >>> 24) & 0xFF) < ALPHA_CUTOFF || next != argb) break;
                            x++;
                        }
                        runs.add(new PixelRun(y, startX, x, argb));
                    }
                }

                if (!runs.isEmpty()) {
                    customEntries.add(new PixelEmblem(
                            fileName, stripExtension(fileName), w, h, runs.toArray(PixelRun[]::new)));
                }
            } catch (Throwable t) {
                rejectedFiles.add(fileName);
            }
        }
    }

    private static boolean isSupportedImage(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg");
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static void ensureDefaultDir() {
        try { Files.createDirectories(DEFAULT_DIR); } catch (IOException ignored) {}
    }

    private static void loadConfig() {
        try {
            if (Files.isRegularFile(CONFIG_FILE)) {
                String saved = Files.readString(CONFIG_FILE, StandardCharsets.UTF_8).strip();
                if (!saved.isEmpty()) {
                    Path p = Path.of(saved);
                    if (Files.isDirectory(p)) {
                        selectedDir = p;
                        return;
                    }
                }
            }
        } catch (Throwable ignored) {}
        selectedDir = DEFAULT_DIR;
    }

    private static void saveConfig() {
        try {
            Files.createDirectories(CONFIG_FILE.getParent());
            Files.writeString(CONFIG_FILE, selectedDir.toAbsolutePath().toString(), StandardCharsets.UTF_8);
        } catch (IOException ignored) {}
    }
}
