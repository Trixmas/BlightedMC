package fr.moussax.bedrock.utils;

import net.md_5.bungee.api.ChatColor;
import org.bukkit.Color;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Utilities for translating Minecraft formatting codes and parsing RGB colors.
 */
public final class ColorUtils {

    private static final Pattern HEX_PATTERN = Pattern.compile("&#([A-Fa-f0-9]{6})");
    private static final Pattern RAW_HEX_PATTERN = Pattern.compile("^#?[0-9a-fA-F]{6}$");

    private ColorUtils() {
    }

    /**
     * Translates legacy ({@code &a}) and hexadecimal ({@code &#RRGGBB})
     * color codes into Minecraft formatting sequences.
     *
     * @param text the text to translate
     * @return the formatted text
     */
    public static String colorize(@NonNull String text) {
        var translated = HEX_PATTERN.matcher(text)
                .replaceAll(match -> ChatColor.of("#" + match.group(1)).toString());
        return ChatColor.translateAlternateColorCodes('&', translated);
    }

    /**
     * Translates formatting codes in each line, preserving their order.
     *
     * @param lines the lines to translate
     * @return a new, unmodifiable list of formatted lines
     * @see #colorize(String)
     */
    public static List<String> colorize(@NonNull List<String> lines) {
        return lines.stream().map(ColorUtils::colorize).toList();
    }

    /**
     * Parses a hexadecimal RGB value into a Bukkit {@link Color}.
     *
     * @param hex the color in {@code RRGGBB} or {@code #RRGGBB} format, case-insensitive
     * @return the corresponding RGB color
     * @throws IllegalArgumentException if the value is not a valid six-digit hexadecimal color
     */
    public static Color fromHex(@NonNull String hex) {
        if (!RAW_HEX_PATTERN.matcher(hex).matches()) {
            throw new IllegalArgumentException("Invalid hex color: " + hex);
        }
        var cleaned = hex.startsWith("#") ? hex.substring(1) : hex;
        return Color.fromRGB(Integer.parseInt(cleaned, 16));
    }
}
