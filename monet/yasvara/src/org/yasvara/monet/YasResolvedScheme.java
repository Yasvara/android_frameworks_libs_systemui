/*
 * SPDX-FileCopyrightText: The Yasvara Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.yasvara.monet;

import android.annotation.NonNull;

import com.google.ux.material.libmonet.dynamiccolor.DynamicScheme;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * A spec resolved to colours: the light and dark schemes, and the values of the three fabricated
 * overlays SystemUI applies (`accent`, `neutral`, `dynamic`), under the resource names
 * ThemeOverlayController gives them.
 */
public final class YasResolvedScheme {
    /** One overlay value: an `android:color/…` resource name and its colour. */
    public static final class Entry {
        @NonNull public final String resourceName;
        public final int argb;

        Entry(@NonNull String resourceName, int argb) {
            this.resourceName = resourceName;
            this.argb = argb;
        }

        @Override
        public String toString() {
            return resourceName + "=" + String.format(Locale.ROOT, "%08X", argb);
        }
    }

    @NonNull public final YasColorSpec spec;
    /** The seed the scheme was built from, after the wallpaper source was resolved. */
    public final int seed;
    /** The contrast level used: the spec's, or the system's when the spec follows it. */
    public final double contrast;
    public final boolean pureBlack;
    @NonNull public final DynamicScheme light;
    @NonNull public final DynamicScheme dark;
    @NonNull public final List<Entry> accent;
    @NonNull public final List<Entry> neutral;
    @NonNull public final List<Entry> dynamic;
    /** SHA-256 of every overlay value, sorted, as 12 hex digits. */
    @NonNull public final String fingerprint;

    YasResolvedScheme(YasColorSpec spec, int seed, double contrast, boolean pureBlack,
            DynamicScheme light, DynamicScheme dark, List<Entry> accent, List<Entry> neutral,
            List<Entry> dynamic) {
        this.spec = spec;
        this.seed = seed;
        this.contrast = contrast;
        this.pureBlack = pureBlack;
        this.light = light;
        this.dark = dark;
        this.accent = Collections.unmodifiableList(accent);
        this.neutral = Collections.unmodifiableList(neutral);
        this.dynamic = Collections.unmodifiableList(dynamic);
        this.fingerprint = fingerprint(accent, neutral, dynamic);
    }

    /** The colour of `android:color/system_{@code name}_light` or `…_dark`, if it is set. */
    public Integer role(String name, boolean dark) {
        String resource = "android:color/system_" + name + (dark ? "_dark" : "_light");
        for (List<Entry> group : List.of(dynamic, neutral, accent)) {
            for (Entry entry : group) {
                if (entry.resourceName.equals(resource)) return entry.argb;
            }
        }
        return null;
    }

    static String fingerprint(List<Entry> accent, List<Entry> neutral, List<Entry> dynamic) {
        List<String> lines = new ArrayList<>(accent.size() + neutral.size() + dynamic.size());
        for (List<Entry> group : List.of(accent, neutral, dynamic)) {
            for (Entry entry : group) lines.add(entry.toString());
        }
        Collections.sort(lines);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (String line : lines) {
                digest.update(line.getBytes(StandardCharsets.UTF_8));
                digest.update((byte) '\n');
            }
            byte[] hash = digest.digest();
            StringBuilder hex = new StringBuilder();
            for (int i = 0; i < 6; i++) hex.append(String.format(Locale.ROOT, "%02x", hash[i]));
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is always present on Android.
            throw new IllegalStateException(e);
        }
    }
}
