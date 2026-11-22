/*
 * SPDX-FileCopyrightText: The Yasvara Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.yasvara.monet;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The curated colour presets: each is a whole spec, not just a seed. They are
 * editorial, shipped as `color_presets.json` next to this class.
 */
public final class YasPresets {
    private static final String TAG = "YasPresets";
    private static final String RESOURCE = "color_presets.json";

    /** One preset: an id, its Indonesian name, the English one, and the spec it applies. */
    public static final class Preset {
        @NonNull public final String id;
        @NonNull public final String name;
        @NonNull public final String englishName;
        @NonNull public final YasColorSpec spec;

        Preset(String id, String name, String englishName, YasColorSpec spec) {
            this.id = id;
            this.name = name;
            this.englishName = englishName;
            this.spec = spec;
        }
    }

    private static volatile List<Preset> sPresets;

    private YasPresets() {}

    /** Every preset, in display order; empty if the file is missing or unreadable. */
    @NonNull
    public static List<Preset> all() {
        List<Preset> presets = sPresets;
        if (presets == null) {
            presets = Collections.unmodifiableList(load());
            sPresets = presets;
        }
        return presets;
    }

    @Nullable
    public static Preset find(@Nullable String id) {
        if (id == null) return null;
        for (Preset preset : all()) {
            if (preset.id.equals(id)) return preset;
        }
        return null;
    }

    private static List<Preset> load() {
        List<Preset> presets = new ArrayList<>();
        try (InputStream in = YasPresets.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                Log.w(TAG, "No " + RESOURCE);
                return presets;
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            in.transferTo(bytes);
            JSONArray array = new JSONObject(bytes.toString(StandardCharsets.UTF_8))
                    .getJSONArray("presets");
            for (int i = 0; i < array.length(); i++) {
                JSONObject preset = array.optJSONObject(i);
                if (preset == null) continue;
                JSONObject spec = preset.optJSONObject("spec");
                String id = preset.optString("id", "");
                if (spec == null || id.isEmpty()) continue;
                presets.add(new Preset(id, preset.optString("name", id),
                        preset.optString("en", id), YasColorSpec.fromJson(spec)));
            }
        } catch (IOException | JSONException e) {
            Log.w(TAG, "Unreadable " + RESOURCE, e);
        }
        return presets;
    }
}
