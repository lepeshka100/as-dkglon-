package com.example.chunkoptimizer;

import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class ChunkConfig {
    public static boolean enabled = true;
    /** 0 = авто (первое копьё в хотбаре), 1..9 = конкретный слот хотбара */
    public static int slot = 0;
    /** Дальность удара копья в блоках (сервер всё равно проверяет настоящую дальность копья) */
    public static double reach = 4.5;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("chunk-optimizer.properties");
    }

    public static void load() {
        try {
            Path f = file();
            if (!Files.exists(f)) return;
            Properties p = new Properties();
            try (InputStream in = Files.newInputStream(f)) { p.load(in); }
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "true"));
            slot = Math.max(0, Math.min(9, Integer.parseInt(p.getProperty("slot", "0"))));
            reach = Math.max(3.0, Math.min(8.0, Double.parseDouble(p.getProperty("reach", "4.5"))));
        } catch (Exception ignored) {}
    }

    public static void save() {
        try {
            Properties p = new Properties();
            p.setProperty("enabled", Boolean.toString(enabled));
            p.setProperty("slot", Integer.toString(slot));
            p.setProperty("reach", Double.toString(reach));
            try (OutputStream out = Files.newOutputStream(file())) { p.store(out, "Chunk-optimizer"); }
        } catch (Exception ignored) {}
    }
}
