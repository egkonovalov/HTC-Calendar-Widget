package com.egkonovalov.htcsenseclock;

import java.nio.charset.StandardCharsets;

/** Native mode10 class-name hashing and built-in class IDs recovered from libmode10.so. */
public final class HtcM10ClassId {
    private HtcM10ClassId() {}

    public static final int TIMELINE = 0x19930c9c;
    public static final int TRANSFORM_NODE = 0x71a430e7;
    public static final int NULL = 0x7c89d520;
    public static final int CAMERA = 0x2b4171ce;
    public static final int LIGHT = 0x0d999e3d;
    public static final int MODEL = 0x0daef3d6;
    public static final int SPRITE = 0x51a63a9c;
    public static final int TEXT = 0x7c8cdcea;
    public static final int FONT = 0x7c8558dc;
    public static final int POLYGONAL_FONT = 0x6c80bf31;
    public static final int TEXTURE = 0x3a31ad76;
    public static final int MATERIAL = 0x4c4bb974;
    public static final int SOUND = 0x0e1bd04e;
    public static final int SOUND_CLIP = 0x5d2dde16;
    public static final int GAUSSIAN_BLUR_EFFECT = 0x17bce842;
    public static final int BLEND_MODE_EFFECT = 0x2be6a1bc;
    public static final int DIRECTIONAL_BLUR_EFFECT = 0x51c58a15;
    public static final int MESH = 0x7c890592;

    /**
     * Mirrors the native helper at 0x4153c:
     * hash starts at 5381, then hash = hash * 33 + each encoded byte,
     * with the sign bit cleared before returning the class/property ID.
     *
     * Built-in mode10 names are ASCII. UTF-8 preserves those bytes exactly.
     */
    public static int hash(String name) {
        if (name == null) throw new IllegalArgumentException("name is required");
        byte[] bytes = name.getBytes(StandardCharsets.UTF_8);
        int value = 5381;
        for (byte item : bytes) {
            value = value * 33 + (item & 0xff);
        }
        return value & 0x7fffffff;
    }

    /** Returns the original built-in mode10 class name, or null if unknown. */
    public static String nameForId(int id) {
        switch (id) {
            case TIMELINE: return "Timeline";
            case TRANSFORM_NODE: return "TransformNode";
            case NULL: return "Null";
            case CAMERA: return "Camera";
            case LIGHT: return "Light";
            case MODEL: return "Model";
            case SPRITE: return "Sprite";
            case TEXT: return "Text";
            case FONT: return "Font";
            case POLYGONAL_FONT: return "PolygonalFont";
            case TEXTURE: return "Texture";
            case MATERIAL: return "Material";
            case SOUND: return "Sound";
            case SOUND_CLIP: return "SoundClip";
            case GAUSSIAN_BLUR_EFFECT: return "GaussianBlurEffect";
            case BLEND_MODE_EFFECT: return "BlendModeEffect";
            case DIRECTIONAL_BLUR_EFFECT: return "DirectionalBlurEffect";
            case MESH: return "Mesh";
            default: return null;
        }
    }
}
