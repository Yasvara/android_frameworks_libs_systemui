/*
 * SPDX-FileCopyrightText: The Yasvara Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.yasvara.monet;

import android.annotation.Nullable;
import android.app.WallpaperColors;

import com.android.systemui.monet.ColorScheme;

import java.util.List;

/** Picks the seed colour a spec is built from. */
public final class YasSeedResolver {
    /** Candidates offered for a wallpaper. */
    public static final int MAX_CANDIDATES = 5;

    private YasSeedResolver() {}

    /**
     * A wallpaper's seed candidates, best first, ranked as ThemeOverlayController ranks them, so
     * candidate 0 is the seed stock SystemUI would pick.
     */
    public static List<Integer> candidates(@Nullable WallpaperColors colors) {
        if (colors == null) return List.of();
        List<Integer> seeds = ColorScheme.getSeedColors(colors);
        return seeds.size() > MAX_CANDIDATES ? seeds.subList(0, MAX_CANDIDATES) : seeds;
    }

    /**
     * The seed of {@code spec}. For a wallpaper source, the stored seed is kept while it is still
     * one of the wallpaper's candidates (it was picked there), and otherwise the candidate at the
     * stored index is taken: the wallpaper changed, and the spec follows it.
     */
    public static int seed(YasColorSpec spec, @Nullable WallpaperColors wallpaper) {
        if (spec.source == YasColorSpec.Source.WALLPAPER) {
            List<Integer> candidates = candidates(wallpaper);
            if (!candidates.isEmpty()) {
                if (spec.primary != null && candidates.contains(spec.primary)) return spec.primary;
                return candidates.get(Math.min(spec.sourceIndex, candidates.size() - 1));
            }
        }
        return spec.primary != null ? spec.primary : ColorScheme.GOOGLE_BLUE;
    }
}
