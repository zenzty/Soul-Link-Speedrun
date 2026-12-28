package net.zenzty.soullink.server.i18n;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import java.io.BufferedReader;
import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.zenzty.soullink.SoulLink;
import net.zenzty.soullink.common.SoulLinkConstants;

/** Server-side per-player translations backed by the lang JSON files in the mod jar. */
public final class Translations {

    private static final String DEFAULT_LOCALE = "en_us";
    private static final String LANG_DIR = "assets/" + SoulLinkConstants.MOD_ID + "/lang";
    private static final int WRAP_WIDTH = 30;
    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("%(?:([1-9]\\d*)\\$)?s|%%");
    private static final Gson GSON = new Gson();
    private static final Type STRING_MAP_TYPE = new TypeToken<Map<String, String>>() {}.getType();
    private static final Component PREFIX = Component.empty()
            .append(Component.literal("[").withStyle(ChatFormatting.DARK_GRAY))
            .append(Component.literal("SoulLink").withStyle(ChatFormatting.RED))
            .append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY));

    private record BundleSet(Map<String, Map<String, String>> bundles, List<String> locales) {}

    private static volatile BundleSet state = new BundleSet(Map.of(), List.of());

    private Translations() {}

    public static void load() {
        Path langDir = FabricLoader.getInstance()
                .getModContainer(SoulLinkConstants.MOD_ID)
                .flatMap(container -> container.findPath(LANG_DIR))
                .orElse(null);

        Map<String, Map<String, String>> loaded = new LinkedHashMap<>();
        if (langDir != null) {
            for (Map.Entry<String, Path> entry : discoverBundlePaths(langDir).entrySet()) {
                Map<String, String> entries = loadBundleFromPath(entry.getValue());
                if (!entries.isEmpty()) {
                    loaded.put(entry.getKey(), entries);
                }
            }
        }
        List<String> locales = List.copyOf(loaded.keySet());
        state = new BundleSet(Map.copyOf(loaded), locales);
        SoulLink.LOGGER.info("Loaded {} language bundle(s): {}", locales.size(), locales);
    }

    private static Map<String, Path> discoverBundlePaths(Path dir) {
        List<Map.Entry<String, Path>> found = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir)) {
            files.filter(Files::isRegularFile).forEach(path -> {
                String name = path.getFileName().toString();
                if (name.endsWith(".json")) {
                    String locale = normalize(name.substring(0, name.length() - ".json".length()));
                    if (!locale.isEmpty()) {
                        found.add(Map.entry(locale, path));
                    }
                }
            });
        } catch (Exception e) {
            SoulLink.LOGGER.warn("Could not list language directory {}: {}", dir, e.getMessage());
        }

        found.sort(Comparator.comparing((Map.Entry<String, Path> e) -> !DEFAULT_LOCALE.equals(e.getKey()))
                .thenComparing(Map.Entry::getKey));

        Map<String, Path> ordered = new LinkedHashMap<>();
        for (Map.Entry<String, Path> entry : found) {
            ordered.putIfAbsent(entry.getKey(), entry.getValue());
        }
        return ordered;
    }

    private static Map<String, String> loadBundleFromPath(Path path) {
        try (BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return parseBundle(reader);
        } catch (Exception e) {
            SoulLink.LOGGER.error("Failed to load language bundle {}: {}", path, e.getMessage());
            return Map.of();
        }
    }

    private static Map<String, String> parseBundle(Reader reader) {
        Map<String, String> parsed = GSON.fromJson(reader, STRING_MAP_TYPE);
        if (parsed == null || parsed.isEmpty()) {
            return Map.of();
        }
        Map<String, String> clean = new HashMap<>(parsed.size());
        for (Map.Entry<String, String> entry : parsed.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null) {
                clean.put(entry.getKey(), entry.getValue());
            }
        }
        return Map.copyOf(clean);
    }

    public static Component prefix() {
        return PREFIX;
    }

    static boolean isSupported(String locale) {
        if (locale == null || locale.isBlank()) {
            return false;
        }
        return state.bundles().containsKey(normalize(locale));
    }

    static String normalize(String locale) {
        if (locale == null || locale.isBlank()) {
            return "";
        }
        return locale.trim().toLowerCase(Locale.ROOT).replace('-', '_');
    }

    public static String matchLocale(String rawLocale) {
        BundleSet current = state;
        String normalized = normalize(rawLocale);
        if (normalized.isEmpty()) {
            return DEFAULT_LOCALE;
        }
        if (current.bundles().containsKey(normalized)) {
            return normalized;
        }
        int separator = normalized.indexOf('_');
        String prefix = separator > 0 ? normalized.substring(0, separator) : normalized;
        String canonical = prefix + "_" + prefix;
        if (current.bundles().containsKey(canonical)) {
            return canonical;
        }
        for (String available : current.locales()) {
            if (available.equals(prefix) || available.startsWith(prefix + "_")) {
                return available;
            }
        }
        return DEFAULT_LOCALE;
    }

    public static String detectClientLocale(ServerPlayer player) {
        if (player == null) {
            return DEFAULT_LOCALE;
        }
        return matchLocale(player.clientInformation().language());
    }

    public static String effectiveLocale(ServerPlayer player, String overrideLocale) {
        if (overrideLocale != null && state.bundles().containsKey(overrideLocale)) {
            return overrideLocale;
        }
        return detectClientLocale(player);
    }

    public static String resolveLocale(ServerPlayer player) {
        if (player == null) {
            return DEFAULT_LOCALE;
        }
        return effectiveLocale(player, PlayerLanguageStore.get(player.getUUID()));
    }

    public static String resolveLocale(CommandSourceStack source) {
        if (source != null && source.getEntity() instanceof ServerPlayer player) {
            return resolveLocale(player);
        }
        return DEFAULT_LOCALE;
    }

    private static String getLanguageDisplayName(String locale) {
        return raw(matchLocale(locale), "soullink.language.name");
    }

    public static Component selectionDisplayName(ServerPlayer player, String overrideLocale, Style style) {
        if (overrideLocale == null || !state.bundles().containsKey(overrideLocale)) {
            String detected = detectClientLocale(player);
            return component(detected, style, "soullink.language.auto", getLanguageDisplayName(detected));
        }
        return Component.literal(getLanguageDisplayName(overrideLocale)).setStyle(style);
    }

    public static String nextSelection(ServerPlayer player, String currentOverride) {
        String detected = detectClientLocale(player);
        List<String> locales = state.locales();
        List<String> cycle = new ArrayList<>(locales.size());
        cycle.add(null);
        for (String locale : locales) {
            if (!locale.equals(detected)) {
                cycle.add(locale);
            }
        }
        if (cycle.size() <= 1) {
            return null;
        }
        int index = cycle.indexOf(currentOverride);
        if (index < 0) {
            return cycle.get(1);
        }
        return cycle.get((index + 1) % cycle.size());
    }

    private static String raw(String locale, String key) {
        Map<String, Map<String, String>> bundles = state.bundles();
        Map<String, String> bundle = bundles.get(locale);
        if (bundle != null) {
            String value = bundle.get(key);
            if (value != null) {
                return value;
            }
        }
        Map<String, String> fallback = bundles.get(DEFAULT_LOCALE);
        if (fallback != null) {
            String value = fallback.get(key);
            if (value != null) {
                return value;
            }
        }
        return key;
    }

    public static List<Component> wrap(String locale, ChatFormatting color, String key) {
        Style style = Style.EMPTY.withItalic(false).applyFormat(color);
        String text = raw(locale, key).replace("%%", "%");
        List<Component> lines = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            if (paragraph.isBlank() || paragraph.length() <= WRAP_WIDTH) {
                lines.add(Component.literal(paragraph).setStyle(style));
                continue;
            }
            StringBuilder current = new StringBuilder();
            for (String word : paragraph.split(" ")) {
                if (word.isEmpty()) {
                    continue;
                }
                if (!current.isEmpty() && current.length() + 1 + word.length() > WRAP_WIDTH) {
                    lines.add(Component.literal(current.toString()).setStyle(style));
                    current.setLength(0);
                }
                if (!current.isEmpty()) {
                    current.append(' ');
                }
                current.append(word);
            }
            if (!current.isEmpty()) {
                lines.add(Component.literal(current.toString()).setStyle(style));
            }
        }
        return lines;
    }

    public static MutableComponent component(String locale, Style baseStyle, String key, Object... args) {
        String template = raw(locale, key);
        if (args == null || args.length == 0) {
            return Component.literal(template.replace("%%", "%")).setStyle(baseStyle);
        }
        MutableComponent result = Component.empty().setStyle(baseStyle);
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(template);
        int nextArg = 0;
        int lastEnd = 0;
        while (matcher.find()) {
            if (matcher.start() > lastEnd) {
                result.append(Component.literal(template.substring(lastEnd, matcher.start())));
            }
            if ("%%".equals(matcher.group())) {
                result.append(Component.literal("%"));
            } else {
                int argIndex = parseArgIndex(matcher.group(1), nextArg);
                if (matcher.group(1) == null) {
                    nextArg++;
                }
                if (argIndex >= 0 && argIndex < args.length) {
                    Object arg = args[argIndex];
                    if (arg instanceof Component comp) {
                        result.append(comp.copy());
                    } else {
                        result.append(Component.literal(String.valueOf(arg)));
                    }
                } else {
                    result.append(Component.literal(matcher.group()));
                }
            }
            lastEnd = matcher.end();
        }
        if (lastEnd < template.length()) {
            result.append(Component.literal(template.substring(lastEnd)));
        }
        return result;
    }

    private static int parseArgIndex(String explicitGroup, int sequentialIndex) {
        if (explicitGroup == null) {
            return sequentialIndex;
        }
        try {
            return Integer.parseInt(explicitGroup) - 1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    public static MutableComponent component(String locale, ChatFormatting color, String key, Object... args) {
        return component(locale, Style.EMPTY.withColor(color), key, args);
    }

    public static MutableComponent component(ServerPlayer player, Style baseStyle, String key, Object... args) {
        return component(resolveLocale(player), baseStyle, key, args);
    }

    public static MutableComponent component(ServerPlayer player, ChatFormatting color, String key, Object... args) {
        return component(resolveLocale(player), Style.EMPTY.withColor(color), key, args);
    }

    public static MutableComponent prefixed(String locale, String key, Object... args) {
        return Component.empty().append(PREFIX).append(component(locale, ChatFormatting.GRAY, key, args));
    }

    public static MutableComponent prefixed(ServerPlayer player, String key, Object... args) {
        return prefixed(resolveLocale(player), key, args);
    }

    public static MutableComponent prefixed(CommandSourceStack source, String key, Object... args) {
        return prefixed(resolveLocale(source), key, args);
    }

    public static void broadcast(MinecraftServer server, Function<String, Component> messageBuilder) {
        if (server == null) {
            return;
        }
        Map<String, Component> cache = new HashMap<>(4);
        Component consoleMessage = cache.computeIfAbsent(DEFAULT_LOCALE, messageBuilder);
        server.getPlayerList()
                .broadcastSystemMessage(
                        consoleMessage, player -> cache.computeIfAbsent(resolveLocale(player), messageBuilder), false);
    }

    public static void broadcastPrefixed(MinecraftServer server, String key, Object... args) {
        broadcast(server, locale -> prefixed(locale, key, args));
    }

    public static void broadcastOverlay(MinecraftServer server, Function<String, Component> messageBuilder) {
        broadcastOverlay(server, player -> true, messageBuilder);
    }

    public static void broadcastOverlay(
            MinecraftServer server, Predicate<ServerPlayer> filter, Function<String, Component> messageBuilder) {
        if (server == null) {
            return;
        }
        Map<String, Component> cache = new HashMap<>(4);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (filter.test(player)) {
                player.sendOverlayMessage(cache.computeIfAbsent(resolveLocale(player), messageBuilder));
            }
        }
    }
}
