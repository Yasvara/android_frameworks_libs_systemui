/*
 * SPDX-FileCopyrightText: The Yasvara Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.yasvara.monet;

import android.util.Pair;

import com.google.ux.material.libmonet.dynamiccolor.DynamicColor;
import com.google.ux.material.libmonet.dynamiccolor.DynamicScheme;

import java.util.ArrayList;
import java.util.List;

/**
 * The Yasvara colour engine: resolves a {@link YasColorSpec} to the colours of
 * the three system overlays. SystemUI and Laras link the same code, so a preview and the applied
 * scheme are the same bits.
 */
public final class YasvaraMonet {
    private static final String PREFIX = "android:color/system_";

    private YasvaraMonet() {}

    /**
     * Resolves {@code spec} for {@code seed} (see {@link YasSeedResolver#seed}).
     *
     * @param systemContrast the accessibility contrast, used when the spec follows the system
     * @param pureBlack the Lineage pure black setting, which applies to the dark scheme
     */
    public static YasResolvedScheme resolve(YasColorSpec spec, int seed, double systemContrast,
            boolean pureBlack) {
        double contrast = spec.contrast != null ? spec.contrast : systemContrast;
        DynamicScheme light = YasSchemeBuilder.build(spec, seed, false, contrast);
        DynamicScheme dark = YasSchemeBuilder.build(spec, seed, true, contrast);
        YasRoles.Groups roles = YasRoles.groups(
                new YasRoles.Tones(spec.surfaceTone, spec.accentTone, pureBlack));
        return new YasResolvedScheme(spec, seed, contrast, pureBlack, light, dark,
                entries(roles.accent, light, dark), entries(roles.neutral, light, dark),
                entries(roles.dynamic, light, dark));
    }

    /** As ThemeOverlayController.assignColorsToOverlay names and fills them. */
    private static List<YasResolvedScheme.Entry> entries(List<Pair<String, DynamicColor>> roles,
            DynamicScheme light, DynamicScheme dark) {
        List<YasResolvedScheme.Entry> entries = new ArrayList<>(roles.size() * 2);
        for (Pair<String, DynamicColor> role : roles) {
            String prefix = PREFIX + role.first;
            entries.add(new YasResolvedScheme.Entry(prefix + "_light", role.second.getArgb(light)));
            entries.add(new YasResolvedScheme.Entry(prefix + "_dark", role.second.getArgb(dark)));
        }
        return entries;
    }
}
