/*
 * SPDX-FileCopyrightText: The Yasvara Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.yasvara.monet;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

/**
 * Keeps `Settings.Secure.theme_customization_overlay_packages`, the key stock pickers and a stock
 * SystemUI read, in step with a Yasvara colour spec.
 *
 * <p>{@link #mirror} writes the spec's base fields (source, style, seed) into the AOSP JSON and
 * keeps every other field, such as font, shape and icon pack choices, so the stock pickers show
 * the right state and a stock SystemUI builds a close approximation. {@link #migrate} goes the
 * other way, for users who come from a stock or another ROM's setup.
 */
public final class YasAospMirror {
    private static final String TAG = "YasAospMirror";

    public static final String SYSTEM_PALETTE = "android.theme.customization.system_palette";
    public static final String ACCENT_COLOR = "android.theme.customization.accent_color";
    public static final String THEME_STYLE = "android.theme.customization.theme_style";
    public static final String COLOR_SOURCE = "android.theme.customization.color_source";
    public static final String COLOR_INDEX = "android.theme.customization.color_index";
    public static final String COLOR_BOTH = "android.theme.customization.color_both";
    public static final String TIMESTAMP = "_applied_timestamp";

    static final String SOURCE_HOME = "home_wallpaper";
    static final String SOURCE_LOCK = "lock_wallpaper";
    static final String SOURCE_PRESET = "preset";

    /** EvoX's chroma boost, a percentage; Infinity's tone factor has no MCU-native equivalent. */
    static final String EVOX_CHROMA_BOOST = "_chroma_boost";
    static final String INFINITY_LUMINANCE = "_luminance_factor";

    private YasAospMirror() {}

    /** The AOSP JSON with {@code spec} (resolved to {@code seed}) written into it. */
    @NonNull
    public static String mirror(@Nullable String aospJson, @NonNull YasColorSpec spec, int seed,
            long now) {
        JSONObject o = parse(aospJson);
        try {
            String hex = String.format(Locale.ROOT, "%06X", seed & 0xFFFFFF);
            if (spec.source == YasColorSpec.Source.WALLPAPER) {
                o.put(COLOR_SOURCE, spec.lockWallpaper ? SOURCE_LOCK : SOURCE_HOME);
                o.put(COLOR_INDEX, String.valueOf(spec.sourceIndex));
                // Whether home and lock share a wallpaper is the picker's to say; keep it.
                if (!o.has(COLOR_BOTH)) o.put(COLOR_BOTH, "1");
            } else {
                o.put(COLOR_SOURCE, SOURCE_PRESET);
                o.remove(COLOR_INDEX);
            }
            o.put(SYSTEM_PALETTE, hex);
            o.put(ACCENT_COLOR, hex);
            o.put(THEME_STYLE, spec.style.aospName());
            o.put(TIMESTAMP, now);
        } catch (JSONException e) {
            // Only non-finite numbers throw; none are written.
            throw new IllegalStateException(e);
        }
        return o.toString();
    }

    /**
     * The AOSP JSON back on the home wallpaper's colours, as a fresh stock setup has it; other
     * fields (fonts, shapes, icon packs) are kept.
     */
    @NonNull
    public static String reset(@Nullable String aospJson, long now) {
        JSONObject o = parse(aospJson);
        o.remove(SYSTEM_PALETTE);
        o.remove(ACCENT_COLOR);
        o.remove(COLOR_INDEX);
        try {
            o.put(COLOR_SOURCE, SOURCE_HOME);
            o.put(THEME_STYLE, YasStyle.TONAL_SPOT.aospName());
            o.put(TIMESTAMP, now);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        return o.toString();
    }

    /**
     * A draft spec for what the AOSP JSON describes, for a user who has no Yasvara spec yet. It is
     * never written by itself; the user applies it.
     */
    @NonNull
    public static YasColorSpec migrate(@Nullable String aospJson) {
        JSONObject o = parse(aospJson);
        YasColorSpec.Builder spec = new YasColorSpec.Builder();
        String source = o.optString(COLOR_SOURCE, SOURCE_HOME);
        int index = parseInt(o.optString(COLOR_INDEX, "0"));
        if (SOURCE_PRESET.equals(source)) {
            spec.setSource(YasColorSpec.Source.CUSTOM, false, 0);
        } else {
            spec.setSource(YasColorSpec.Source.WALLPAPER, SOURCE_LOCK.equals(source), index);
        }
        spec.setPrimary(YasColorSpec.parseColor(o.optString(SYSTEM_PALETTE, null)));
        spec.setStyle(YasStyle.parse(o.optString(THEME_STYLE, null)));
        double boost = o.optDouble(EVOX_CHROMA_BOOST, Double.NaN);
        if (!Double.isNaN(boost)) spec.setChroma(YasColorSpec.A1, 1 + boost / 100);
        if (o.has(INFINITY_LUMINANCE)) {
            Log.i(TAG, "Dropping " + INFINITY_LUMINANCE + ": tone factors break contrast");
        }
        return spec.build();
    }

    private static JSONObject parse(@Nullable String json) {
        if (json == null || json.isBlank()) return new JSONObject();
        try {
            return new JSONObject(json);
        } catch (JSONException e) {
            Log.w(TAG, "Unreadable AOSP theme JSON; starting over");
            return new JSONObject();
        }
    }

    private static int parseInt(String text) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
