package com.egkonovalov.htcsenseclock;

import android.content.Context;
import android.text.format.DateFormat;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.Rect;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Renderer for New Desire Launcher's JSON + PNG AClock scenes.
 *
 * This is intentionally separate from the HTC Fusion FX / M10 compatibility path.
 * The first implementation reproduces the recovered ordered bitmap-layer rules.
 */
public final class AClockRenderer {
    private static final float REFERENCE_WIDTH = 426.0f;
    private static final Map<String, Scene> SCENES = new HashMap<>();
    private static final Map<String, Bitmap> BITMAPS = new HashMap<>();
    private static final Paint BITMAP_PAINT = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    private AClockRenderer() {}

    public static synchronized Bitmap render(Context context, String sceneName,
                                             int width, int height, long timeMillis) {
        if (context == null || width <= 0 || height <= 0) return null;
        try {
            Scene scene = getScene(context, sceneName);
            Bitmap output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(output);
            canvas.drawColor(Color.TRANSPARENT);
            drawScene(context, canvas, sceneName, scene, width, height, timeMillis);
            return output;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Scene getScene(Context context, String sceneName) throws Exception {
        if (sceneName == null || !sceneName.matches("[a-z0-9_]+")) {
            throw new IllegalArgumentException("Invalid AClock scene name");
        }
        Scene cached = SCENES.get(sceneName);
        if (cached != null) return cached;

        String path = "aclock/" + sceneName + ".json";
        byte[] bytes;
        try (InputStream input = context.getAssets().open(path);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            bytes = output.toByteArray();
        }
        String json = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
        if (!json.isEmpty() && json.charAt(0) == '\ufeff') json = json.substring(1);
        JSONObject root = new JSONObject(json);
        JSONArray sourceLayers = root.getJSONArray("layers");
        List<Layer> layers = new ArrayList<>(sourceLayers.length());
        for (int i = 0; i < sourceLayers.length(); i++) {
            JSONObject item = sourceLayers.getJSONObject(i);
            String texture = item.getString("tex");
            String filename = item.optString("layer", texture + ".png");
            if (filename.contains("/") || filename.contains("\\")) {
                throw new IllegalArgumentException("Unsafe AClock texture path");
            }
            layers.add(new Layer(
                    texture,
                    item.getString("kind"),
                    (float) item.optDouble("s", 1.0),
                    (float) item.optDouble("x", 0.0),
                    (float) item.optDouble("y", 0.0),
                    filename,
                    (float) item.optDouble("px", 0.0),
                    (float) item.optDouble("py", 0.0),
                    (float) item.optDouble("rate", 0.0),
                    (float) item.optDouble("a", 1.0),
                    (float) item.optDouble("rot", 0.0),
                    item.optInt("zone", 0)
            ));
        }
        Scene scene = new Scene((float) root.optDouble("tilt", 1.0), layers);
        SCENES.put(sceneName, scene);
        return scene;
    }

    private static Bitmap getBitmap(Context context, String filename) throws Exception {
        Bitmap bitmap = BITMAPS.get(filename);
        if (bitmap != null && !bitmap.isRecycled()) return bitmap;
        try (InputStream input = context.getAssets().open("aclock/" + filename)) {
            bitmap = BitmapFactory.decodeStream(input);
        }
        if (bitmap == null) throw new IllegalStateException("Cannot decode AClock texture " + filename);
        BITMAPS.put(filename, bitmap);
        return bitmap;
    }

    private static void drawScene(Context context, Canvas canvas, String sceneName, Scene scene,
                                  int width, int height, long timeMillis) throws Exception {
        float scale = ((float) width / REFERENCE_WIDTH) * scene.tilt;
        float centerX = width / 2.0f;
        float centerY = height / 2.0f;
        Calendar[] clocks = new Calendar[] {
                Calendar.getInstance(TimeZone.getDefault(), Locale.getDefault()),
                Calendar.getInstance(TimeZone.getDefault(), Locale.getDefault())
        };
        clocks[0].setTimeInMillis(timeMillis);
        clocks[1].setTimeInMillis(timeMillis);

        for (Layer layer : scene.layers) {
            Bitmap bitmap = getBitmap(context, layer.filename);
            Calendar clock = clocks[Math.max(0, Math.min(1, layer.zone))];
            int hour = clock.get(Calendar.HOUR_OF_DAY);
            int minute = clock.get(Calendar.MINUTE);
            int second = clock.get(Calendar.SECOND);

            float alpha = clamp01(layer.alpha);
            if ("day".equals(layer.kind)) alpha *= daylightFactor(hour + minute / 60.0f);
            if (alpha <= 0.0f) continue;
            BITMAP_PAINT.setAlpha(Math.round(255.0f * alpha));

            int save = canvas.save();
            canvas.translate(centerX + layer.pivotX * scale, centerY + layer.pivotY * scale);
            canvas.scale(layer.scale * scale, layer.scale * scale);

            float angle = layer.rotation;
            switch (layer.kind) {
                case "hour":
                    angle += (hour % 12) * 30.0f + minute * 0.5f;
                    break;
                case "minute":
                    angle += minute * 6.0f + second * 0.1f;
                    break;
                case "second":
                    angle += second * 6.0f;
                    break;
                case "ringm":
                    angle += -6.0f * minute;
                    break;
                case "rings":
                    angle += -6.0f * second;
                    break;
                case "fixed":
                    break;
                default:
                    if (layer.rate != 0.0f) {
                        float secondsIntoHour = (timeMillis % 3_600_000L) / 1000.0f;
                        angle += (layer.rate * secondsIntoHour) % 360.0f;
                    }
                    break;
            }
            if (angle != 0.0f) canvas.rotate(angle);

            float drawX;
            float drawY;
            if ("fixed".equals(layer.kind)) {
                drawX = layer.x;
                drawY = layer.y;
            } else {
                drawX = -bitmap.getWidth() / 2.0f + layer.x;
                drawY = -bitmap.getHeight() / 2.0f + layer.y;
            }
            canvas.drawBitmap(bitmap, drawX, drawY, BITMAP_PAINT);
            canvas.restoreToCount(save);
        }
        BITMAP_PAINT.setAlpha(255);
        drawSceneText(context, canvas, sceneName, scale, centerX, centerY, timeMillis);
    }

    private static void drawSceneText(Context context, Canvas canvas, String sceneName,
                                      float scale, float centerX, float centerY, long timeMillis) {
        // Recovered nn2 text-overlay entry for the default clock_08 face:
        // type=AM/PM, centered at (91.5, 52.4), 20px, grayscale 0.
        if (!"clock_08".equals(sceneName) || DateFormat.is24HourFormat(context)) return;
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(timeMillis);
        String amPm = calendar.get(Calendar.HOUR_OF_DAY) < 12 ? "AM" : "PM";
        Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        textPaint.setTypeface(Typeface.DEFAULT);
        textPaint.setTextSize(20.0f * scale);
        textPaint.setColor(Color.BLACK);
        textPaint.setTextAlign(Paint.Align.CENTER);
        Rect bounds = new Rect();
        textPaint.getTextBounds("H", 0, 1, bounds);
        float x = centerX + 91.5f * scale;
        float y = centerY + 52.4f * scale + bounds.height() / 2.0f;
        canvas.drawText(amPm, x, y, textPaint);
    }

    private static float daylightFactor(float localHour) {
        float morning = clamp01(localHour - 5.5f);
        float evening = clamp01(18.5f - localHour);
        return Math.min(morning, evening);
    }

    private static float clamp01(float value) {
        return Math.max(0.0f, Math.min(1.0f, value));
    }

    private static final class Scene {
        final float tilt;
        final List<Layer> layers;
        Scene(float tilt, List<Layer> layers) {
            this.tilt = tilt;
            this.layers = layers;
        }
    }

    private static final class Layer {
        final String texture;
        final String kind;
        final float scale, x, y, pivotX, pivotY, rate, alpha, rotation;
        final String filename;
        final int zone;

        Layer(String texture, String kind, float scale, float x, float y, String filename,
              float pivotX, float pivotY, float rate, float alpha, float rotation, int zone) {
            this.texture = texture;
            this.kind = kind;
            this.scale = scale;
            this.x = x;
            this.y = y;
            this.filename = filename;
            this.pivotX = pivotX;
            this.pivotY = pivotY;
            this.rate = rate;
            this.alpha = alpha;
            this.rotation = rotation;
            this.zone = zone;
        }
    }
}
