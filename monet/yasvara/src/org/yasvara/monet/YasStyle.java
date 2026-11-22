/*
 * SPDX-FileCopyrightText: The Yasvara Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.yasvara.monet;

import android.content.theming.ThemeStyle;

import com.google.ux.material.libmonet.dynamiccolor.Variant;

/**
 * A colour style: the Material scheme variant a spec is resolved with.
 */
public enum YasStyle {
    TONAL_SPOT(Variant.TONAL_SPOT, ThemeStyle.TONAL_SPOT, "TONAL_SPOT"),
    /** AOSP calls it SPRITZ. */
    NEUTRAL(Variant.NEUTRAL, ThemeStyle.SPRITZ, "SPRITZ"),
    VIBRANT(Variant.VIBRANT, ThemeStyle.VIBRANT, "VIBRANT"),
    EXPRESSIVE(Variant.EXPRESSIVE, ThemeStyle.EXPRESSIVE, "EXPRESSIVE"),
    RAINBOW(Variant.RAINBOW, ThemeStyle.RAINBOW, "RAINBOW"),
    FRUIT_SALAD(Variant.FRUIT_SALAD, ThemeStyle.FRUIT_SALAD, "FRUIT_SALAD"),
    CONTENT(Variant.CONTENT, ThemeStyle.CONTENT, "CONTENT"),
    /** Yasvara-only; AOSP has no such ThemeStyle, so it is mirrored to AOSP as CONTENT. */
    FIDELITY(Variant.FIDELITY, ThemeStyle.CONTENT, "CONTENT"),
    MONOCHROMATIC(Variant.MONOCHROME, ThemeStyle.MONOCHROMATIC, "MONOCHROMATIC"),
    CMF(Variant.CMF, ThemeStyle.CMF, "CMF");

    public final Variant variant;

    /** The AOSP style: the scheme stock SystemUI builds, and what the AOSP key mirrors. */
    @ThemeStyle.Type public final int themeStyle;

    private final String mAospName;

    YasStyle(Variant variant, @ThemeStyle.Type int themeStyle, String aospName) {
        this.variant = variant;
        this.themeStyle = themeStyle;
        mAospName = aospName;
    }

    /** Whether stock SystemUI can build this style's scheme, so the stock path applies. */
    public boolean isStock() {
        return this != FIDELITY;
    }

    /** Low-chroma seeds are kept as they are rather than replaced by Google Blue. */
    public boolean keepsGreySeeds() {
        return this == CONTENT || this == FIDELITY;
    }

    /** Monochrome has no chroma to scale, tint or re-hue. */
    public boolean hasChroma() {
        return this != MONOCHROMATIC;
    }

    /** The name mirrored into the AOSP key's `theme_style` field, as ThemeStyle spells it. */
    public String aospName() {
        return mAospName;
    }

    /** Reads a style name; AOSP's names (SPRITZ) are accepted, unknown ones give the default. */
    public static YasStyle parse(String name) {
        if (name == null) return TONAL_SPOT;
        if (name.equals("SPRITZ")) return NEUTRAL;
        for (YasStyle style : values()) {
            if (style.name().equals(name)) return style;
        }
        return TONAL_SPOT;
    }
}
