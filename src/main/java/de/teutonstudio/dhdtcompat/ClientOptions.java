package de.teutonstudio.dhdtcompat;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

public final class ClientOptions {
    public enum Detail { STANDARD, SIMPLE, DETAILED }

    private static final Logger LOGGER = LogUtils.getLogger();

    private ClientOptions() {}

    private static final class Loaded {
        private static final Detail DETAIL = load(FMLPaths.CONFIGDIR.get());
    }

    public static Detail detail() {
        return Loaded.DETAIL;
    }

    static Detail load(Path directory) {
        Path config = directory.resolve("dhdtcompat-client.properties");
        try {
            if (Files.isRegularFile(config)) {
                return Detail.valueOf(read(config).getProperty("detail", "DETAILED").trim().toUpperCase(Locale.ROOT));
            }
            Path legacy = directory.resolve("terra-video.properties");
            Detail detail = Files.isRegularFile(legacy) ? legacyDetail(read(legacy)) : Detail.DETAILED;
            Properties data = new Properties();
            data.setProperty("detail", detail.name());
            Files.createDirectories(directory);
            try (var output = Files.newOutputStream(config, java.nio.file.StandardOpenOption.CREATE_NEW,
                    java.nio.file.StandardOpenOption.WRITE)) {
                data.store(output, "DistantHorizon DynamicTree Compat. Change detail and restart the client.");
            } catch (IOException failure) {
                LOGGER.warn("Could not save Dynamic Trees LOD settings", failure);
            }
            return detail;
        } catch (IOException | IllegalArgumentException failure) {
            LOGGER.warn("Could not read Dynamic Trees LOD settings. Using DETAILED.", failure);
            return Detail.DETAILED;
        }
    }

    private static Properties read(Path path) throws IOException {
        Properties data = new Properties();
        try (var input = Files.newInputStream(path)) {
            data.load(input);
        }
        return data;
    }

    static Detail legacyDetail(Properties data) {
        if ("false".equalsIgnoreCase(data.getProperty("trees"))) return Detail.STANDARD;
        return "SIMPLE".equalsIgnoreCase(data.getProperty("treeDetail")) ? Detail.SIMPLE : Detail.DETAILED;
    }
}
