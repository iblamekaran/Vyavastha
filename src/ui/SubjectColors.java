package ui;

import java.awt.Color;
import java.util.Map;

/**
 * Shared color palette for subject badges and seat cards across Swing panels.
 */
final class SubjectColors {
    static final class Palette {
        final Color background;
        final Color foreground;
        final Color border;

        Palette(Color background, Color foreground, Color border) {
            this.background = background;
            this.foreground = foreground;
            this.border = border;
        }
    }

    private static final Palette DEFAULT_PALETTE = new Palette(
        new Color(241, 245, 249), new Color(71, 85, 105), new Color(203, 213, 225)
    );

    private static final Map<String, Palette> PALETTES = Map.of(
        "DBMS", new Palette(new Color(224, 242, 254), new Color(3, 105, 161), new Color(186, 230, 253)),
        "JAVA", new Palette(new Color(209, 250, 229), new Color(4, 120, 87), new Color(167, 243, 208)),
        "CN",   new Palette(new Color(243, 232, 255), new Color(126, 34, 206), new Color(233, 213, 255)),
        "OS",   new Palette(new Color(254, 243, 199), new Color(180, 83, 9), new Color(253, 230, 138)),
        "DSA",  new Palette(new Color(255, 228, 230), new Color(190, 18, 60), new Color(254, 205, 211))
    );

    private SubjectColors() {}

    static Palette forSubject(String subjectCode) {
        if (subjectCode == null) return DEFAULT_PALETTE;
        return PALETTES.getOrDefault(subjectCode.trim().toUpperCase(), DEFAULT_PALETTE);
    }
}
