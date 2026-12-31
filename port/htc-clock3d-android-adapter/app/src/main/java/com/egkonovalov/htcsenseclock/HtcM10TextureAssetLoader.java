package com.egkonovalov.htcsenseclock;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;

/** Lazy, cached access to the exact APK textures extracted from HTC resources. */
public final class HtcM10TextureAssetLoader {
    private final AssetManager assets;
    private final Map<String, String> assetByKey;
    private final Map<String, Bitmap> bitmapCache = new LinkedHashMap<>();

    private HtcM10TextureAssetLoader(AssetManager assets, Map<String, String> assetByKey) {
        this.assets = assets;
        this.assetByKey = Collections.unmodifiableMap(new LinkedHashMap<>(assetByKey));
    }

    public static HtcM10TextureAssetLoader open(AssetManager assets)
            throws IOException, JSONException {
        if (assets == null) throw new IllegalArgumentException("AssetManager is required");
        JSONObject map;
        try (InputStream input = assets.open("htc_textures/texture-map.json")) {
            map = new JSONObject(readUtf8(input));
        }
        Map<String, String> paths = new LinkedHashMap<>();
        java.util.Iterator<String> keys = map.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            JSONObject entry = map.optJSONObject(key);
            if (entry == null) continue;
            String asset = entry.optString("asset", "");
            String lower=asset.toLowerCase(java.util.Locale.ROOT);
            if (asset.startsWith("htc_textures/") && (lower.endsWith(".png") || lower.endsWith(".pn")
                    || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
                    || lower.endsWith(".webp") || lower.endsWith(".bmp")))
                paths.put(key, asset);
        }
        return new HtcM10TextureAssetLoader(assets, paths);
    }

    public String resolveKey(String controlName) {
        return HtcM10TextureNameResolver.resolve(controlName, assetByKey.keySet());
    }

    public Bitmap bitmapFor(String controlName) throws IOException {
        String key = resolveKey(controlName);
        if (key == null) return null;
        Bitmap cached = bitmapCache.get(key);
        if (cached != null && !cached.isRecycled()) return cached;
        String path = assetByKey.get(key);
        try (InputStream input = assets.open(path)) {
            Bitmap decoded = BitmapFactory.decodeStream(input);
            if (decoded == null) throw new IOException("Could not decode HTC texture: " + path);
            bitmapCache.put(key, decoded);
            return decoded;
        }
    }

    /** Returns M10 image-control names that have no exact texture-map entry. */
    public List<String> missingTextureControls(HtcM10SceneAssetLoader.Scene scene) {
        List<String> missing = new ArrayList<>();
        if (scene == null) return missing;
        for (HtcM10SceneAssetLoader.Control control : scene.controls) {
            if (HtcM10TextureNameResolver.looksLikeTextureControl(control.name)
                    && resolveKey(control.name) == null) {
                missing.add(control.name);
            }
        }
        return Collections.unmodifiableList(missing);
    }

    public Map<String, String> assetPaths() { return assetByKey; }

    private static String readUtf8(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        return output.toString(StandardCharsets.UTF_8.name());
    }
}
