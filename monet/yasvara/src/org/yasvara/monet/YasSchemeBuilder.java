/*
 * SPDX-FileCopyrightText: The Yasvara Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.yasvara.monet;

import static com.android.systemui.monet.ColorScheme.GOOGLE_BLUE;

import android.graphics.Color;

import com.android.systemui.monet.ColorScheme;
import com.google.ux.material.libmonet.dynamiccolor.ColorSpec.SpecVersion;
import com.google.ux.material.libmonet.dynamiccolor.DynamicScheme;
import com.google.ux.material.libmonet.dynamiccolor.DynamicScheme.Platform;
import com.google.ux.material.libmonet.hct.Hct;
import com.google.ux.material.libmonet.palettes.TonalPalette;
import com.google.ux.material.libmonet.scheme.SchemeFidelity;

import java.util.List;
import java.util.Optional;

/**
 * Builds the Material scheme of a {@link YasColorSpec} (steps 1–6).
 *
 * <p>The starting point is always the scheme stock SystemUI would build for the same seed, style
 * and contrast. When no knob touches the palettes, that scheme is returned as it is, which is what
 * makes a neutral spec byte-identical to stock. Otherwise the palettes are changed before any role
 * is resolved, so every role still goes through the contrast solver.
 */
final class YasSchemeBuilder {
    private static final double MAX_CHROMA = 150.0;
    /** Neutral-variant tint chroma per unit of neutral tint chroma (§4.3 step 4). */
    private static final double VARIANT_TINT_RATIO = 1.33;

    private YasSchemeBuilder() {}

    static DynamicScheme build(YasColorSpec spec, int seed, boolean isDark, double contrast) {
        DynamicScheme base = stock(spec.style, spec.specVersion, seed, isDark, contrast);
        if (!spec.changesPalettes()) return base;

        TonalPalette primary = base.primaryPalette;
        TonalPalette secondary = base.secondaryPalette;
        TonalPalette tertiary = base.tertiaryPalette;
        TonalPalette neutral = base.neutralPalette;
        TonalPalette neutralVariant = base.neutralVariantPalette;

        // Step 3: role seeds.
        if (spec.secondary != null) secondary = reseed(secondary, spec.secondary, spec.overrideMode);
        if (spec.tertiary != null) tertiary = reseed(tertiary, spec.tertiary, spec.overrideMode);
        Double neutralHue = null;
        if (spec.neutral != null) {
            neutralHue = Hct.fromInt(spec.neutral).getHue();
            neutral = reseed(neutral, spec.neutral, spec.overrideMode);
            neutralVariant = TonalPalette.fromHueAndChroma(neutralHue, neutralVariant.getChroma());
        }
        // Step 4: tint the neutrals; a neutral seed's hue wins over the primary's.
        if (spec.tint) {
            double hue = neutralHue != null ? neutralHue : primary.getHue();
            neutral = TonalPalette.fromHueAndChroma(
                    hue, Math.max(neutral.getChroma(), spec.tintStrength));
            neutralVariant = TonalPalette.fromHueAndChroma(
                    hue, Math.max(neutralVariant.getChroma(), VARIANT_TINT_RATIO * spec.tintStrength));
        }
        // Step 5: chroma multipliers. Error is never scaled.
        primary = scale(primary, spec.chroma(YasColorSpec.A1));
        secondary = scale(secondary, spec.chroma(YasColorSpec.A2));
        tertiary = scale(tertiary, spec.chroma(YasColorSpec.A3));
        neutral = scale(neutral, spec.chroma(YasColorSpec.N1));
        neutralVariant = scale(neutralVariant, spec.chroma(YasColorSpec.N2));

        // Step 6.
        return new DynamicScheme(base.sourceColorHctList, base.variant, isDark, contrast,
                base.platform, base.specVersion, primary, secondary, tertiary, neutral,
                neutralVariant, Optional.of(base.errorPalette));
    }

    /**
     * The scheme stock SystemUI builds (`ThemeOverlayController.createOverlays`): SystemUI's
     * {@link ColorScheme} for every AOSP style, with the same seed rules; Fidelity, which AOSP
     * has no style for, follows the same rules and keeps grey seeds as Content does.
     */
    static DynamicScheme stock(YasStyle style, SpecVersion version, int seed, boolean isDark,
            double contrast) {
        if (style.isStock()) {
            return new ColorScheme(seed, isDark, style.themeStyle, contrast, version,
                    Platform.PHONE).getMaterialScheme();
        }
        Hct seedHct = Hct.fromInt(seed == Color.TRANSPARENT ? GOOGLE_BLUE : seed);
        return new SchemeFidelity(List.of(seedHct), isDark, contrast, version, Platform.PHONE);
    }

    private static TonalPalette reseed(TonalPalette palette, int seed, YasColorSpec.OverrideMode mode) {
        Hct hct = Hct.fromInt(seed);
        double chroma = mode == YasColorSpec.OverrideMode.EXACT ? hct.getChroma() : palette.getChroma();
        return TonalPalette.fromHueAndChroma(hct.getHue(), chroma);
    }

    private static TonalPalette scale(TonalPalette palette, double multiplier) {
        if (multiplier == 1.0) return palette;
        double chroma = Math.max(0, Math.min(MAX_CHROMA, palette.getChroma() * multiplier));
        return TonalPalette.fromHueAndChroma(palette.getHue(), chroma);
    }
}
