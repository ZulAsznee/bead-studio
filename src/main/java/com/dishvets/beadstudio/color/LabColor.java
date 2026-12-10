package com.dishvets.beadstudio.color;

/**
 * Immutable representation of a color in the CIELAB (D65/2°) perceptual color space.
 */
public record LabColor(double l, double a, double b) {

    /**
     * Converts a packed sRGB integer (0xRRGGBB or 0xAARRGGBB) to CIELAB (D65).
     *
     * @param rgb packed sRGB integer
     * @return converted CIELAB color
     */
    public static LabColor fromRgb(int rgb) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int bl = rgb & 0xFF;
        return fromRgb(r, g, bl);
    }

    /**
     * Converts 8-bit sRGB channels (0..255) to CIELAB (D65).
     *
     * @param r red channel (0..255)
     * @param g green channel (0..255)
     * @param b blue channel (0..255)
     * @return converted CIELAB color
     */
    public static LabColor fromRgb(int r, int g, int b) {
        double rl = srgbToLinear(r / 255.0);
        double gl = srgbToLinear(g / 255.0);
        double bl = srgbToLinear(b / 255.0);

        // Linear sRGB to CIE XYZ (D65, scaled 0..100)
        double x = (rl * 0.4124564 + gl * 0.3575761 + bl * 0.1804375) * 100.0;
        double y = (rl * 0.2126729 + gl * 0.7151522 + bl * 0.0721750) * 100.0;
        double z = (rl * 0.0193339 + gl * 0.1191920 + bl * 0.9503041) * 100.0;

        // D65 reference white point
        double fx = labF(x / 95.047);
        double fy = labF(y / 100.000);
        double fz = labF(z / 108.883);

        double lStar = 116.0 * fy - 16.0;
        double aStar = 500.0 * (fx - fy);
        double bStar = 200.0 * (fy - fz);

        return new LabColor(lStar, aStar, bStar);
    }

    /**
     * Parses a hex string such as "#DC2626" or "DC2626" into CIELAB.
     *
     * @param hex hex color string
     * @return converted CIELAB color
     */
    public static LabColor fromHex(String hex) {
        return fromRgb(parseHexRgb(hex));
    }

    /**
     * Parses a hex string into a packed 0xRRGGBB integer.
     *
     * @param hex hex color string with optional leading {@code #}
     * @return packed 24-bit RGB integer
     */
    public static int parseHexRgb(String hex) {
        String clean = hex.startsWith("#") ? hex.substring(1) : hex;
        return Integer.parseInt(clean, 16) & 0xFFFFFF;
    }

    /**
     * Returns {@code true} when dark text (#0F172A) has better contrast over the given hex color than white text.
     *
     * @param hex background hex color string
     * @return {@code true} if dark foreground text is recommended
     */
    public static boolean isTextDark(String hex) {
        int rgb = parseHexRgb(hex);
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        double luminance = 0.2126 * srgbToLinear(r / 255.0)
                + 0.7152 * srgbToLinear(g / 255.0)
                + 0.0722 * srgbToLinear(b / 255.0);
        return luminance > 0.34;
    }

    private static double srgbToLinear(double c) {
        return (c <= 0.04045) ? (c / 12.92) : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static double labF(double t) {
        final double epsilon = 216.0 / 24389.0; // (6/29)^3
        final double kappa = 24389.0 / 27.0;
        return (t > epsilon) ? Math.cbrt(t) : ((kappa * t + 16.0) / 116.0);
    }
}
