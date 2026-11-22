/*
 * SPDX-FileCopyrightText: The Yasvara Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.yasvara.monet;

import android.annotation.NonNull;
import android.annotation.Nullable;

import com.google.ux.material.libmonet.dynamiccolor.ColorSpec.SpecVersion;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * The colour spec a user applies: the `Settings.Secure.yasvara_color` document.
 *
 * <p>Immutable. {@link #parse} never throws: every field is read on its own, clamped to its range
 * or given its default, so a document written by an older or newer build, or by hand, always
 * gives a usable spec. Fields this build does not know are kept and written back.
 */
public final class YasColorSpec {
    public static final int VERSION = 1;

    public static final double CHROMA_MIN = 0.0;
    public static final double CHROMA_MAX = 2.5;
    public static final double TINT_MAX = 24.0;
    public static final double TINT_DEFAULT = 8.0;
    public static final double SURFACE_TONE_MAX = 8.0;
    public static final double ACCENT_TONE_MAX = 10.0;
    public static final int MAX_SOURCE_INDEX = 4;

    /** Chroma multiplier slots: the three accent palettes and the two neutral ones. */
    public static final int A1 = 0, A2 = 1, A3 = 2, N1 = 3, N2 = 4;
    private static final String[] CHROMA_KEYS = {"a1", "a2", "a3", "n1", "n2"};

    private static final List<String> KNOWN_KEYS = Arrays.asList(
            "v", "source", "seeds", "overrideMode", "style", "spec", "chroma", "wholePalette",
            "tint", "tone", "contrast", "preset", "fp");

    /** Where the primary seed comes from. */
    public enum Source {
        WALLPAPER("wallpaper"), PRESET("preset"), CUSTOM("custom"), PHOTO("photo");

        public final String key;

        Source(String key) {
            this.key = key;
        }

        static Source parse(String key) {
            for (Source source : values()) {
                if (source.key.equals(key)) return source;
            }
            return WALLPAPER;
        }
    }

    /** How a role seed replaces a palette: its hue only, or its hue and chroma. */
    public enum OverrideMode {
        HUE("hue"), EXACT("exact");

        public final String key;

        OverrideMode(String key) {
            this.key = key;
        }
    }

    public final Source source;
    /** For {@link Source#WALLPAPER}: the lock wallpaper rather than the home one. */
    public final boolean lockWallpaper;
    /** For {@link Source#WALLPAPER}: which of the wallpaper's seed candidates. */
    public final int sourceIndex;
    /** The resolved primary seed; null only before a wallpaper source is resolved. */
    @Nullable public final Integer primary;
    @Nullable public final Integer secondary;
    @Nullable public final Integer tertiary;
    @Nullable public final Integer neutral;
    public final OverrideMode overrideMode;
    public final YasStyle style;
    public final SpecVersion specVersion;
    private final double[] mChroma;
    public final boolean wholePalette;
    public final boolean tint;
    public final double tintStrength;
    /** Surface tone shift, [-8, 8]: positive is softer, negative crisper. */
    public final double surfaceTone;
    /** Accent tone shift, [-10, 10]. */
    public final double accentTone;
    /** The contrast level, [-1, 1], or null to follow the system setting. */
    @Nullable public final Double contrast;
    @Nullable public final String preset;
    /** The fingerprint Laras computed when it wrote the spec, if any. */
    @Nullable public final String fingerprint;
    private final JSONObject mUnknown;

    private YasColorSpec(Builder b) {
        source = b.source;
        lockWallpaper = b.lockWallpaper;
        sourceIndex = clamp(b.sourceIndex, 0, MAX_SOURCE_INDEX);
        primary = b.primary;
        secondary = b.secondary;
        tertiary = b.tertiary;
        neutral = b.neutral;
        overrideMode = b.overrideMode;
        style = b.style;
        specVersion = b.specVersion;
        mChroma = new double[CHROMA_KEYS.length];
        for (int i = 0; i < mChroma.length; i++) {
            mChroma[i] = clamp(b.chroma[i], CHROMA_MIN, CHROMA_MAX, 1.0);
        }
        wholePalette = b.wholePalette;
        tint = b.tint;
        tintStrength = clamp(b.tintStrength, 0, TINT_MAX, TINT_DEFAULT);
        surfaceTone = clamp(b.surfaceTone, -SURFACE_TONE_MAX, SURFACE_TONE_MAX, 0);
        accentTone = clamp(b.accentTone, -ACCENT_TONE_MAX, ACCENT_TONE_MAX, 0);
        contrast = b.contrast == null || b.contrast.isNaN() ? null
                : clamp(b.contrast, -1, 1, 0);
        preset = b.preset;
        fingerprint = b.fingerprint;
        mUnknown = b.unknown;
    }

    /** The chroma multiplier for slot {@link #A1}…{@link #N2}. */
    public double chroma(int slot) {
        return mChroma[slot];
    }

    /** Whether any knob changes the palettes the style would build from the seed. */
    public boolean changesPalettes() {
        if (!style.hasChroma()) return false;
        if (secondary != null || tertiary != null || neutral != null || tint) return true;
        for (double k : mChroma) {
            if (k != 1.0) return true;
        }
        return false;
    }

    /** Whether any knob changes the tone of a role. */
    public boolean changesTones() {
        return surfaceTone != 0 || accentTone != 0;
    }

    public Builder toBuilder() {
        Builder b = new Builder();
        b.source = source;
        b.lockWallpaper = lockWallpaper;
        b.sourceIndex = sourceIndex;
        b.primary = primary;
        b.secondary = secondary;
        b.tertiary = tertiary;
        b.neutral = neutral;
        b.overrideMode = overrideMode;
        b.style = style;
        b.specVersion = specVersion;
        b.chroma = mChroma.clone();
        b.wholePalette = wholePalette;
        b.tint = tint;
        b.tintStrength = tintStrength;
        b.surfaceTone = surfaceTone;
        b.accentTone = accentTone;
        b.contrast = contrast;
        b.preset = preset;
        b.fingerprint = fingerprint;
        b.unknown = mUnknown;
        return b;
    }

    /** Reads a stored spec; null when the text is not a JSON object at all. */
    @Nullable
    public static YasColorSpec parse(@Nullable String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return fromJson(new JSONObject(json));
        } catch (JSONException e) {
            return null;
        }
    }

    /** Reads a spec from JSON; never throws. */
    @NonNull
    public static YasColorSpec fromJson(@NonNull JSONObject o) {
        Builder b = new Builder();
        JSONObject source = o.optJSONObject("source");
        if (source != null) {
            b.source = Source.parse(source.optString("type"));
            b.lockWallpaper = "lock".equals(source.optString("which"));
            b.sourceIndex = source.optInt("index", 0);
        }
        JSONObject seeds = o.optJSONObject("seeds");
        if (seeds != null) {
            b.primary = parseColor(seeds.optString("primary", null));
            b.secondary = parseColor(seeds.optString("secondary", null));
            b.tertiary = parseColor(seeds.optString("tertiary", null));
            b.neutral = parseColor(seeds.optString("neutral", null));
        }
        b.overrideMode = "exact".equals(o.optString("overrideMode"))
                ? OverrideMode.EXACT : OverrideMode.HUE;
        b.style = YasStyle.parse(o.optString("style", null));
        b.specVersion = parseSpecVersion(o.optString("spec", null));
        JSONObject chroma = o.optJSONObject("chroma");
        if (chroma != null) {
            for (int i = 0; i < CHROMA_KEYS.length; i++) {
                b.chroma[i] = chroma.optDouble(CHROMA_KEYS[i], 1.0);
            }
        }
        b.wholePalette = o.optBoolean("wholePalette", false);
        JSONObject tint = o.optJSONObject("tint");
        if (tint != null) {
            b.tint = tint.optBoolean("enabled", false);
            b.tintStrength = tint.optDouble("strength", TINT_DEFAULT);
        }
        JSONObject tone = o.optJSONObject("tone");
        if (tone != null) {
            b.surfaceTone = tone.optDouble("surface", 0);
            b.accentTone = tone.optDouble("accent", 0);
        }
        b.contrast = o.isNull("contrast") ? null : o.optDouble("contrast", Double.NaN);
        b.preset = o.isNull("preset") ? null : o.optString("preset", null);
        b.fingerprint = o.isNull("fp") ? null : o.optString("fp", null);
        JSONObject unknown = new JSONObject();
        Iterator<String> keys = o.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            if (KNOWN_KEYS.contains(key)) continue;
            try {
                unknown.put(key, o.get(key));
            } catch (JSONException e) {
                // Unreachable: the key came from this object.
            }
        }
        b.unknown = unknown;
        return b.build();
    }

    /**
     * The stored form, with keys in a fixed order so equal specs give equal text; the
     * fingerprint is left out when {@code withFingerprint} is false (the canonical form).
     */
    @NonNull
    public String toJson(boolean withFingerprint) {
        try {
            JSONObject o = new JSONObject();
            o.put("v", VERSION);
            o.put("source", new JSONObject()
                    .put("type", source.key)
                    .put("which", lockWallpaper ? "lock" : "home")
                    .put("index", sourceIndex));
            o.put("seeds", new JSONObject()
                    .put("primary", colorOrNull(primary))
                    .put("secondary", colorOrNull(secondary))
                    .put("tertiary", colorOrNull(tertiary))
                    .put("neutral", colorOrNull(neutral)));
            o.put("overrideMode", overrideMode.key);
            o.put("style", style.name());
            o.put("spec", specName(specVersion));
            JSONObject chroma = new JSONObject();
            for (int i = 0; i < CHROMA_KEYS.length; i++) chroma.put(CHROMA_KEYS[i], mChroma[i]);
            o.put("chroma", chroma);
            o.put("wholePalette", wholePalette);
            o.put("tint", new JSONObject().put("enabled", tint).put("strength", tintStrength));
            o.put("tone", new JSONObject().put("surface", surfaceTone).put("accent", accentTone));
            o.put("contrast", contrast == null ? JSONObject.NULL : contrast);
            o.put("preset", preset == null ? JSONObject.NULL : preset);
            Iterator<String> keys = mUnknown.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                o.put(key, mUnknown.get(key));
            }
            if (withFingerprint && fingerprint != null) o.put("fp", fingerprint);
            return o.toString();
        } catch (JSONException e) {
            // Only non-finite numbers throw, and every number is clamped to a finite range.
            throw new IllegalStateException(e);
        }
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof YasColorSpec
                && ((YasColorSpec) other).toJson(true).equals(toJson(true));
    }

    @Override
    public int hashCode() {
        return toJson(true).hashCode();
    }

    @Override
    public String toString() {
        return toJson(true);
    }

    /** `#AARRGGBB`, the form colours are stored in. */
    @NonNull
    public static String formatColor(int argb) {
        return String.format(Locale.ROOT, "#%08X", argb);
    }

    /** Reads `#RRGGBB`, `#AARRGGBB` or the same without `#`; null for anything else. */
    @Nullable
    public static Integer parseColor(@Nullable String text) {
        if (text == null) return null;
        String hex = text.startsWith("#") ? text.substring(1) : text;
        if (hex.length() != 6 && hex.length() != 8) return null;
        try {
            long value = Long.parseLong(hex, 16);
            return hex.length() == 6 ? (int) (0xFF000000L | value) : (int) value;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static SpecVersion parseSpecVersion(@Nullable String name) {
        if ("2021".equals(name)) return SpecVersion.SPEC_2021;
        if ("2025".equals(name)) return SpecVersion.SPEC_2025;
        return SpecVersion.SPEC_2026;
    }

    static String specName(SpecVersion version) {
        switch (version) {
            case SPEC_2021: return "2021";
            case SPEC_2025: return "2025";
            default: return "2026";
        }
    }

    private static Object colorOrNull(@Nullable Integer argb) {
        return argb == null ? JSONObject.NULL : formatColor(argb);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp(double value, double min, double max, double fallback) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return fallback;
        return Math.max(min, Math.min(max, value));
    }

    /** Builds specs; every field starts at the value that leaves the stock scheme unchanged. */
    public static final class Builder {
        Source source = Source.WALLPAPER;
        boolean lockWallpaper;
        int sourceIndex;
        Integer primary;
        Integer secondary;
        Integer tertiary;
        Integer neutral;
        OverrideMode overrideMode = OverrideMode.HUE;
        YasStyle style = YasStyle.TONAL_SPOT;
        SpecVersion specVersion = SpecVersion.SPEC_2026;
        double[] chroma = {1.0, 1.0, 1.0, 1.0, 1.0};
        boolean wholePalette;
        boolean tint;
        double tintStrength = TINT_DEFAULT;
        double surfaceTone;
        double accentTone;
        Double contrast;
        String preset;
        String fingerprint;
        JSONObject unknown = new JSONObject();

        public Builder setSource(Source source, boolean lockWallpaper, int index) {
            this.source = source;
            this.lockWallpaper = lockWallpaper;
            this.sourceIndex = index;
            return this;
        }

        public Builder setPrimary(@Nullable Integer argb) {
            primary = argb;
            return this;
        }

        public Builder setSecondary(@Nullable Integer argb) {
            secondary = argb;
            return this;
        }

        public Builder setTertiary(@Nullable Integer argb) {
            tertiary = argb;
            return this;
        }

        public Builder setNeutral(@Nullable Integer argb) {
            neutral = argb;
            return this;
        }

        public Builder setOverrideMode(OverrideMode mode) {
            overrideMode = mode;
            return this;
        }

        public Builder setStyle(YasStyle style) {
            this.style = style;
            return this;
        }

        public Builder setSpecVersion(SpecVersion version) {
            specVersion = version;
            return this;
        }

        public Builder setChroma(int slot, double multiplier) {
            chroma[slot] = multiplier;
            return this;
        }

        public Builder setWholePalette(boolean whole) {
            wholePalette = whole;
            return this;
        }

        public Builder setTint(boolean enabled, double strength) {
            tint = enabled;
            tintStrength = strength;
            return this;
        }

        public Builder setTones(double surface, double accent) {
            surfaceTone = surface;
            accentTone = accent;
            return this;
        }

        public Builder setContrast(@Nullable Double level) {
            contrast = level;
            return this;
        }

        public Builder setPreset(@Nullable String id) {
            preset = id;
            return this;
        }

        public Builder setFingerprint(@Nullable String fp) {
            fingerprint = fp;
            return this;
        }

        public YasColorSpec build() {
            return new YasColorSpec(this);
        }
    }
}
