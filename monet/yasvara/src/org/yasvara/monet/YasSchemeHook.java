/*
 * SPDX-FileCopyrightText: The Yasvara Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.yasvara.monet;

import android.annotation.Nullable;
import android.app.WallpaperColors;

/**
 * Where the platform's colour overlays come from when a user has a Yasvara colour spec: the one
 * call ThemeOverlayController (and later the server's theme service) makes before its own code.
 */
public interface YasSchemeHook {
    /**
     * The scheme to apply for {@code userId}, or null to let the stock code build it (no spec,
     * an unusable spec, or safe mode). Callers treat a thrown exception like null.
     *
     * @param wallpaper the home wallpaper's colours, as the caller tracks them
     * @param systemContrast the accessibility contrast level, for specs that follow it
     */
    @Nullable
    YasResolvedScheme resolve(int userId, @Nullable WallpaperColors wallpaper, double systemContrast);
}
