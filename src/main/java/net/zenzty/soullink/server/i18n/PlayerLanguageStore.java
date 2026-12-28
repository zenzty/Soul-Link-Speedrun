package net.zenzty.soullink.server.i18n;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.zenzty.soullink.SoulLink;

/** Persists per-player language overrides in the Fabric config directory. */
public final class PlayerLanguageStore {

    private static final String FILENAME = "soullink_languages.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type STRING_MAP_TYPE = new TypeToken<Map<String, String>>() {}.getType();
    private static final Map<UUID, String> OVERRIDES = new ConcurrentHashMap<>();

    private PlayerLanguageStore() {}

    public static synchronized void load() {
        OVERRIDES.clear();
        Path path = getConfigPath();
        if (!Files.isRegularFile(path)) {
            return;
        }
        try {
            String json = Files.readString(path, StandardCharsets.UTF_8);
            Map<String, String> parsed = GSON.fromJson(json, STRING_MAP_TYPE);
            if (parsed != null) {
                for (Map.Entry<String, String> entry : parsed.entrySet()) {
                    try {
                        UUID playerId = UUID.fromString(entry.getKey());
                        String normalized = Translations.normalize(entry.getValue());
                        if (!normalized.isEmpty()) {
                            OVERRIDES.put(playerId, normalized);
                        }
                    } catch (IllegalArgumentException e) {
                        SoulLink.LOGGER.debug("Skipping invalid UUID in {}: {}", path, entry.getKey());
                    }
                }
            }
        } catch (Exception e) {
            SoulLink.LOGGER.warn("Could not load language config {}: {}", path, e.getMessage());
        }
    }

    public static String get(UUID playerId) {
        if (playerId == null) {
            return null;
        }
        String locale = OVERRIDES.get(playerId);
        return Translations.isSupported(locale) ? locale : null;
    }

    public static synchronized void set(UUID playerId, String locale) {
        if (playerId == null) {
            return;
        }
        String normalized = (locale == null || locale.isBlank()) ? null : Translations.normalize(locale);
        if (normalized != null && !Translations.isSupported(normalized)) {
            normalized = null;
        }
        if (Objects.equals(OVERRIDES.get(playerId), normalized)) {
            return;
        }
        if (normalized == null) {
            OVERRIDES.remove(playerId);
        } else {
            OVERRIDES.put(playerId, normalized);
        }
        write(getConfigPath());
    }

    private static void write(Path path) {
        try {
            if (OVERRIDES.isEmpty()) {
                Files.deleteIfExists(path);
                return;
            }
            Map<String, String> serialized = new TreeMap<>();
            for (Map.Entry<UUID, String> entry : OVERRIDES.entrySet()) {
                serialized.put(entry.getKey().toString(), entry.getValue());
            }
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(path, GSON.toJson(serialized), StandardCharsets.UTF_8);
        } catch (IOException e) {
            SoulLink.LOGGER.warn("Could not save language config {}: {}", path, e.getMessage());
        }
    }

    private static Path getConfigPath() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILENAME);
    }
}
