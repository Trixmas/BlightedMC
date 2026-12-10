package fr.moussax.bedrock.text;

import org.bukkit.ChatColor;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;

/**
 * Utility class for formatting values and text.
 */
public final class Formatter {
    private static final DecimalFormat DECIMAL_FORMAT = new DecimalFormat("#,###");

    private Formatter() {
    }

    /**
     * Capitalizes the first letter of a string and lowercases the rest.
     *
     * @param text the string to capitalize
     * @return capitalized string
     */
    public static String capitalize(String text) {
        if (text.isEmpty()) {
            return text;
        }
        return text.substring(0, 1).toUpperCase() + text.substring(1).toLowerCase();
    }

    /**
     * Converts UPPER_CASE_UNDERSCORE format to Title Case with spaces.
     *
     * @param input the enum-style string to format
     * @return formatted string (e.g., "RANGED_WEAPON" → "Ranged Weapon")
     */
    public static String formatEnumName(@Nullable String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }

        String[] words = input.split("_");
        StringBuilder formatted = new StringBuilder();

        for (int i = 0; i < words.length; i++) {
            String word = words[i].toLowerCase();
            formatted.append(Character.toUpperCase(word.charAt(0)))
                    .append(word.substring(1));
            if (i < words.length - 1) {
                formatted.append(' ');
            }
        }

        return formatted.toString();
    }

    /**
     * Formats time in seconds to "mm:ss" format.
     *
     * @param timeInSeconds time in seconds
     * @return formatted time string (e.g., 123 → "02:03")
     */
    public static String formatTime(long timeInSeconds) {
        long minutes = timeInSeconds / 60;
        long seconds = timeInSeconds % 60;
        return String.format("%02d:%02d", minutes, seconds);
    }

    /**
     * Formats a double to a string with specified decimal places.
     *
     * @param value         the value to format
     * @param decimalPlaces number of decimal places
     * @return formatted string (e.g., 1.97349873, 3 → "1.973")
     */
    public static String formatDouble(double value, int decimalPlaces) {
        if (decimalPlaces == 0 || value == Math.floor(value)) {
            return String.format("%.0f", value);
        }
        String format = "%." + decimalPlaces + "f";
        return String.format(format, value).replaceAll("\\.?0+$", "");
    }

    /**
     * Formats a double with comma separators.
     *
     * @param value the value to format
     * @return formatted string with commas (e.g., 1234.56 → "1,235")
     */
    public static String formatDecimalWithCommas(double value) {
        return DECIMAL_FORMAT.format(value);
    }

    /**
     * Compacts large numbers into abbreviated format (K, M, B).
     *
     * @param value the number to compact
     * @return compact notation (e.g., 1500 → "1.5k", 2_000_000 → "2M")
     */
    public static String compactNumber(int value) {
        String[] units = {"", "k", "M", "B"};
        int unitIndex = 0;

        double compactValue = value;
        while (compactValue >= 1000 && unitIndex < units.length - 1) {
            compactValue /= 1000;
            unitIndex++;
        }

        BigDecimal decimal = new BigDecimal(compactValue);
        decimal = decimal.setScale(1, RoundingMode.HALF_EVEN);
        String formatted = decimal.stripTrailingZeros().toPlainString();

        return formatted + units[unitIndex];
    }

    /**
     * Converts an integer to Roman numeral representation.
     *
     * @param number the number to convert (1-3999)
     * @return Roman numeral string
     * @throws IllegalArgumentException if the number is out of the valid range
     */
    public static String toRomanNumeral(int number) {
        if (number <= 0 || number > 3999) {
            throw new IllegalArgumentException("Number out of range for Roman numerals: " + number);
        }

        String[] thousands = {"", "M", "MM", "MMM"};
        String[] hundreds = {"", "C", "CC", "CCC", "CD", "D", "DC", "DCC", "DCCC", "CM"};
        String[] tens = {"", "X", "XX", "XXX", "XL", "L", "LX", "LXX", "LXXX", "XC"};
        String[] ones = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX"};

        return thousands[number / 1000]
                + hundreds[(number % 1000) / 100]
                + tens[(number % 100) / 10]
                + ones[number % 10];
    }

    /**
     * Creates a segmented progress bar using {@code "-"} for each segment
     * and {@link ChatColor#WHITE} for unfilled segments.
     *
     * @param percent the current progress value
     * @param max     the total number of segments
     * @param bar     the progress value required to fill one segment
     * @param color   the color of filled segments
     * @return the formatted progress bar
     */
    public static String createProgressBar(double percent, double max, double bar, ChatColor color) {
        return createProgressBar(percent, max, bar, "-", color, ChatColor.WHITE);
    }

    /**
     * Creates a segmented progress bar with a custom symbol and
     * {@link ChatColor#WHITE} for unfilled segments.
     *
     * @param percent the current progress value
     * @param max     the total number of segments
     * @param bar     the progress value required to fill one segment
     * @param symbol  the string repeated for each segment
     * @param color   the color of filled segments
     * @return the formatted progress bar
     */
    public static String createProgressBar(double percent, double max, double bar, String symbol, ChatColor color) {
        return createProgressBar(percent, max, bar, symbol, color, ChatColor.WHITE);
    }

    /**
     * Creates a segmented progress bar with a shared symbol and
     * independent colors for filled and empty segments.
     *
     * @param percent     the current progress value
     * @param max         the total number of segments
     * @param bar         the progress value required to fill one segment
     * @param symbol      the string repeated for each segment
     * @param filledColor the color of filled segments
     * @param emptyColor  the color of empty segments
     * @return the formatted progress bar
     */
    public static String createProgressBar(
            double percent,
            double max,
            double bar,
            String symbol,
            ChatColor filledColor,
            ChatColor emptyColor
    ) {
        return createProgressBar(percent, max, bar, symbol, symbol, filledColor.toString(), emptyColor.toString());
    }

    /**
     * Creates a segmented progress bar with independent symbols and formatting
     * prefixes for filled and empty segments.
     *
     * <p>The number of filled segments is calculated by dividing the current
     * progress by the value represented by one segment. Fractional segments
     * are discarded, and the result is clamped to the total segment count.</p>
     *
     * <p>A non-positive segment value produces an entirely empty bar.
     * The total segment count is truncated to a non-negative integer.
     * Both formatting prefixes are included even when their respective
     * segment counts are zero.</p>
     *
     * @param percent      the current progress value, not necessarily a percentage
     * @param max          the total number of segments
     * @param bar          the progress value required to fill one segment
     * @param filledSymbol the string repeated for each filled segment
     * @param emptySymbol  the string repeated for each empty segment
     * @param filledColor  the formatting prefix for filled segments
     * @param emptyColor   the formatting prefix for empty segments
     * @return the formatted progress bar, with filled segments preceding empty segments
     */
    public static String createProgressBar(
            double percent,
            double max,
            double bar,
            String filledSymbol,
            String emptySymbol,
            String filledColor,
            String emptyColor
    ) {
        int totalBars = Math.max(0, (int) max);
        int filledBars = bar > 0
                ? Math.clamp((int) (percent / bar), 0, totalBars)
                : 0;
        int emptyBars = totalBars - filledBars;

        return filledColor + filledSymbol.repeat(filledBars)
                + emptyColor + emptySymbol.repeat(emptyBars);
    }

    /**
     * Pads {@code text} with leading spaces so its visual center aligns with the
     * visual center of {@code referenceLine} in Minecraft's default font.
     *
     * <p>Leading spaces on {@code referenceLine} are treated as a left margin and
     * preserved in the offset calculation. Uses a bold space ({@code §l §r}, 5px)
     * alongside regular spaces (4px) when needed for 1-pixel alignment.</p>
     *
     * @param referenceLine formatted line to center against (such as a progress bar)
     * @param text          formatted text to center beneath the reference line
     * @return {@code text} prefixed with the calculated leading spaces
     */
    public static String centerBelow(String referenceLine, String text) {
        int leadingMarginPx = 0;
        int charIndex = 0;
        while (charIndex < referenceLine.length()) {
            char character = referenceLine.charAt(charIndex);
            if (character == '§' && charIndex + 1 < referenceLine.length()) {
                charIndex += 2;
                continue;
            }
            if (character == ' ') {
                leadingMarginPx += 4;
                charIndex++;
            } else {
                break;
            }
        }

        int referenceContentWidth = getMinecraftPixelWidth(referenceLine) - leadingMarginPx;
        int textWidth = getMinecraftPixelWidth(text);
        int targetLeftPx = leadingMarginPx + (referenceContentWidth - textWidth) / 2;

        if (targetLeftPx <= 0) {
            return text;
        }

        int regularSpaces = targetLeftPx / 4;
        int remainder = targetLeftPx % 4;

        return switch (remainder) {
            case 1 -> " ".repeat(Math.max(0, regularSpaces - 1)) + "§l §r" + text;
            case 3 -> " ".repeat(regularSpaces) + "§l §r" + text;
            default -> " ".repeat(regularSpaces) + text;
        };
    }

    /**
     * Calculates the rendered pixel width of a legacy-formatted string in Minecraft's
     * default font, accounting for {@code §l} bold width (+1px per glyph).
     *
     * @param text legacy-formatted string
     * @return width in pixels
     */
    public static int getMinecraftPixelWidth(String text) {
        if (text == null || text.isEmpty()) return 0;

        int width = 0;
        boolean bold = false;

        for (int charIndex = 0; charIndex < text.length(); charIndex++) {
            char character = text.charAt(charIndex);
            if (character == '§' && charIndex + 1 < text.length()) {
                char formatCode = Character.toLowerCase(text.charAt(++charIndex));
                if (formatCode == 'l') {
                    bold = true;
                } else if (formatCode == 'r' || (formatCode >= '0' && formatCode <= '9') || (formatCode >= 'a' && formatCode <= 'f')) {
                    bold = false;
                }
                continue;
            }
            width += getCharPixelWidth(character) + (bold ? 1 : 0);
        }
        return width;
    }

    private static int getCharPixelWidth(char character) {
        return switch (character) {
            case 'i', '!', '.', ',', ':', ';', '|', '\'' -> 2;
            case 'l', '`' -> 3;
            case 'I', 't', '[', ']', '(', ')', '{', '}', ' ', '"', '*' -> 4;
            case 'f', 'k', '<', '>' -> 5;
            case '@', '~', '■' -> 7;
            default -> 6;
        };
    }
}
