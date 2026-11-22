/*
 * SPDX-FileCopyrightText: The Yasvara Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.yasvara.monet;

import com.google.ux.material.libmonet.contrast.Contrast;
import com.google.ux.material.libmonet.utils.ColorUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Checks the text pairs users read most against WCAG contrast.
 */
public final class YasContrastGuard {
    public enum Verdict { OK, WARN, BLOCK }

    /** Foreground role and its background, by overlay name. */
    static final String[][] PAIRS = {
            {"on_primary", "primary"},
            {"on_surface", "surface"},
            {"on_surface_variant", "surface_container_highest"},
            {"on_primary_container", "primary_container"},
            {"on_secondary_container", "secondary_container"},
            {"on_tertiary_container", "tertiary_container"},
            {"on_error", "error"},
    };

    public static final double TEXT = 4.5;
    public static final double LARGE_TEXT = 3.0;

    /** One checked pair in one mode. */
    public static final class Pair {
        public final String foreground;
        public final String background;
        public final boolean dark;
        public final double ratio;

        Pair(String foreground, String background, boolean dark, double ratio) {
            this.foreground = foreground;
            this.background = background;
            this.dark = dark;
            this.ratio = ratio;
        }

        @Override
        public String toString() {
            return foreground + "/" + background + (dark ? " dark " : " light ")
                    + String.format(java.util.Locale.ROOT, "%.2f", ratio);
        }
    }

    private YasContrastGuard() {}

    /** Every pair in both modes. */
    public static List<Pair> pairs(YasResolvedScheme scheme) {
        List<Pair> pairs = new ArrayList<>();
        for (boolean dark : new boolean[] {false, true}) {
            for (String[] pair : PAIRS) {
                Integer fg = scheme.role(pair[0], dark);
                Integer bg = scheme.role(pair[1], dark);
                if (fg == null || bg == null) continue;
                pairs.add(new Pair(pair[0], pair[1], dark, ratio(fg, bg)));
            }
        }
        return pairs;
    }

    /** BLOCK below large-text contrast or for unreadable body text, WARN below text contrast. */
    public static Verdict verdict(YasResolvedScheme scheme) {
        Verdict verdict = Verdict.OK;
        for (Pair pair : pairs(scheme)) {
            boolean body = pair.foreground.equals("on_surface");
            if (pair.ratio < LARGE_TEXT || (body && pair.ratio < TEXT)) return Verdict.BLOCK;
            if (pair.ratio < TEXT) verdict = Verdict.WARN;
        }
        return verdict;
    }

    /** WCAG contrast ratio of two opaque colours. */
    public static double ratio(int a, int b) {
        return Contrast.ratioOfYs(
                ColorUtils.yFromLstar(ColorUtils.lstarFromArgb(a)),
                ColorUtils.yFromLstar(ColorUtils.lstarFromArgb(b)));
    }
}
