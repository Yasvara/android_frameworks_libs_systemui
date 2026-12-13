/*
 * SPDX-FileCopyrightText: The Yasvara Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.yasvara.monet;

import android.util.Pair;

import com.android.systemui.monet.DynamicColors;
import com.google.ux.material.libmonet.dynamiccolor.DynamicColor;
import com.google.ux.material.libmonet.dynamiccolor.DynamicScheme;
import com.google.ux.material.libmonet.dynamiccolor.ToneDeltaPair;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The colour roles of the three system overlays, with the tone knobs.3 step 7
 * applied (surface tone, accent tone, pure black).
 *
 * <p>Material roles refer to one another: `on_surface` is solved for contrast against `surface`,
 * `primary_container` keeps a tone distance from `primary`. Those references point at the stock
 * role objects, so replacing only the roles a knob changes would leave their foregrounds solved
 * against the old tones. Instead, every role is rebuilt so that its backgrounds and tone partners
 * are the rebuilt roles too; a knob then moves the roles it names, and the contrast solver
 * re-solves everything that depends on them. With no tone knob set, the stock roles are returned
 * untouched.
 */
final class YasRoles {
    /** Every surface level, in the order of §4.3 step 7. */
    private static final String[] SURFACES = {
            "background", "surface", "surface_dim", "surface_bright",
            "surface_container_lowest", "surface_container_low", "surface_container",
            "surface_container_high", "surface_container_highest", "surface_variant",
    };

    /** Pure black tones of the dark surfaces; the elevation steps survive, so cards still show. */
    private static final Map<String, Double> PURE_BLACK = Map.of(
            "background", 0.0,
            "surface", 0.0,
            "surface_dim", 0.0,
            "surface_container_lowest", 0.0,
            "surface_container_low", 4.0,
            "surface_container", 6.0,
            "surface_container_high", 10.0,
            "surface_container_highest", 14.0,
            "surface_bright", 18.0);

    /**
     * Pure black tones of the dark neutral shades that legacy themes draw backgrounds with
     * (DeviceDefault uses neutral1 900 for windows and 800 for panels).
     */
    private static final Map<String, Double> PURE_BLACK_SHADES = Map.of(
            "neutral1_1000", 0.0, "neutral1_900", 0.0, "neutral1_800", 6.0, "neutral1_700", 12.0,
            "neutral2_1000", 0.0, "neutral2_900", 0.0, "neutral2_800", 6.0, "neutral2_700", 12.0);

    private static final String[] ACCENTS = {
            "primary", "secondary", "tertiary",
            "primary_container", "secondary_container", "tertiary_container",
    };

    private static final double LIGHT_SURFACE_MIN = 80.0;
    private static final double DARK_SURFACE_MAX = 30.0;

    /** The tone knobs; {@link #NONE} leaves every role as stock defines it. */
    static final class Tones {
        static final Tones NONE = new Tones(0, 0, false);

        final double surface;
        final double accent;
        final boolean pureBlack;

        Tones(double surface, double accent, boolean pureBlack) {
            this.surface = surface;
            this.accent = accent;
            this.pureBlack = pureBlack;
        }

        boolean isNone() {
            return surface == 0 && accent == 0 && !pureBlack;
        }
    }

    /** The roles of the three overlays, by the names ThemeOverlayController gives them. */
    static final class Groups {
        final List<Pair<String, DynamicColor>> accent;
        final List<Pair<String, DynamicColor>> neutral;
        final List<Pair<String, DynamicColor>> dynamic;

        Groups(List<Pair<String, DynamicColor>> accent, List<Pair<String, DynamicColor>> neutral,
                List<Pair<String, DynamicColor>> dynamic) {
            this.accent = accent;
            this.neutral = neutral;
            this.dynamic = dynamic;
        }
    }

    private YasRoles() {}

    /**
     * The overlay roles for {@code tones}. Built fresh on each call, as stock does: a role caches
     * its colours per scheme and is not safe to share between threads.
     */
    static Groups groups(Tones tones) {
        List<Pair<String, DynamicColor>> accent = toPairs(DynamicColors.getAllAccentPalette());
        List<Pair<String, DynamicColor>> neutral = toPairs(DynamicColors.getAllNeutralPalette());
        List<Pair<String, DynamicColor>> dynamic = new ArrayList<>();
        appendPairs(dynamic, DynamicColors.getAllDynamicColorsMapped());
        appendPairs(dynamic, DynamicColors.getCustomColorsMapped());
        if (tones.isNone()) return new Groups(accent, neutral, dynamic);

        Relinker relinker = new Relinker(toneOverrides(tones));
        return new Groups(accent, relinker.all(neutral), relinker.all(dynamic));
    }

    private static List<Pair<String, DynamicColor>> toPairs(Map<String, DynamicColor> map) {
        List<Pair<String, DynamicColor>> out = new ArrayList<>(map.size());
        appendPairs(out, map);
        return out;
    }

    private static void appendPairs(
            List<Pair<String, DynamicColor>> out, Map<String, DynamicColor> map) {
        for (Map.Entry<String, DynamicColor> entry : map.entrySet()) {
            out.add(new Pair<>(entry.getKey(), entry.getValue()));
        }
    }

    private static Map<String, ToneOverride> toneOverrides(Tones tones) {
        Map<String, ToneOverride> overrides = new HashMap<>();
        if (tones.surface != 0 || tones.pureBlack) {
            for (String name : SURFACES) {
                Double black = tones.pureBlack ? PURE_BLACK.get(name) : null;
                // Pure black fixes the dark surfaces; the surface knob still moves the light ones.
                overrides.put(name, (s, tone) -> {
                    if (s.isDark && black != null) return black;
                    if (tones.surface == 0) return tone;
                    return s.isDark
                            ? clamp(tone + tones.surface, 0, DARK_SURFACE_MAX)
                            : clamp(tone - tones.surface, LIGHT_SURFACE_MIN, 100);
                });
            }
        }
        if (tones.pureBlack) {
            PURE_BLACK_SHADES.forEach((name, black) ->
                    overrides.put(name, (s, tone) -> s.isDark ? black : tone));
        }
        if (tones.accent != 0) {
            for (String name : ACCENTS) {
                overrides.put(name, (s, tone) ->
                        clamp(tone + (s.isDark ? -tones.accent : tones.accent), 0, 100));
            }
        }
        return overrides;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /**
     * Rebuilds roles so that every reference between them (background, second background, tone
     * delta pair) resolves to the rebuilt role of the same name, with tone overrides applied.
     */
    private static final class Relinker {
        private final Map<String, ToneOverride> mOverrides;
        private final Map<String, DynamicColor> mRebuilt = new HashMap<>();

        Relinker(Map<String, ToneOverride> overrides) {
            mOverrides = overrides;
        }

        List<Pair<String, DynamicColor>> all(List<Pair<String, DynamicColor>> roles) {
            List<Pair<String, DynamicColor>> out = new ArrayList<>(roles.size());
            for (Pair<String, DynamicColor> role : roles) {
                out.add(new Pair<>(role.first, relink(role.second)));
            }
            return out;
        }

        DynamicColor relink(DynamicColor color) {
            if (color == null) return null;
            DynamicColor rebuilt = mRebuilt.get(color.name);
            if (rebuilt != null) return rebuilt;

            DynamicColor.Builder builder = color.toBuilder();
            ToneOverride override = mOverrides.get(color.name);
            if (override != null) {
                Function<DynamicScheme, Double> tone = color.tone;
                builder.setTone(s -> override.apply(s, tone.apply(s)));
            }
            // A role made with DynamicColor's value constructor wraps even an absent contrast
            // curve, which the builder rejects without a background. Without a background the
            // curve is never read, so dropping it changes nothing.
            if (color.background == null) builder.setContrastCurve(null);
            // References are resolved lazily, when a colour is computed, so cycles are harmless.
            if (color.background != null) {
                Function<DynamicScheme, DynamicColor> background = color.background;
                builder.setBackground(s -> relink(background.apply(s)));
            }
            if (color.secondBackground != null) {
                Function<DynamicScheme, DynamicColor> second = color.secondBackground;
                builder.setSecondBackground(s -> relink(second.apply(s)));
            }
            if (color.toneDeltaPair != null) {
                Function<DynamicScheme, ToneDeltaPair> pair = color.toneDeltaPair;
                builder.setToneDeltaPair(s -> relink(pair.apply(s)));
            }
            rebuilt = builder.build();
            mRebuilt.put(color.name, rebuilt);
            return rebuilt;
        }

        private ToneDeltaPair relink(ToneDeltaPair pair) {
            if (pair == null) return null;
            DynamicColor a = relink(pair.getRoleA());
            DynamicColor b = relink(pair.getRoleB());
            // The two constructors are the only ways a pair is made: stayTogether=false only
            // exists with the EXACT constraint.
            return pair.getStayTogether()
                    ? new ToneDeltaPair(a, b, pair.getDelta(), pair.getPolarity(),
                            pair.getConstraint())
                    : new ToneDeltaPair(a, b, pair.getDelta(), pair.getPolarity(), false);
        }
    }

    /** Changes a role's tone, given the scheme and the tone its own definition gives. */
    @FunctionalInterface
    private interface ToneOverride {
        double apply(DynamicScheme scheme, double tone);
    }
}
