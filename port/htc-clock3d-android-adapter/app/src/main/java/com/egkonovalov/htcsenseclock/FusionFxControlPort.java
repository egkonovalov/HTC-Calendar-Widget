package com.egkonovalov.htcsenseclock;

/**
 * Renderer-independent contract for the original HTC Fusion FX control operations.
 *
 * The Android 16 renderer will implement this contract over decoded M10 data.
 * The original proprietary native engine is not bundled or assumed to work on Android 16.
 */
public interface FusionFxControlPort {
    boolean hasControl(String controlName);

    void setText(String controlName, CharSequence text);

    void setVisible(String controlName, boolean visible);

    void setFrame(String timelineName, float frame);

    void playMarker(String timelineName, String markerName,
                    FusionFxPlaybackMode mode, float speed,
                    boolean triggerEvent, int delayFrames,
                    FusionFxTimeMapFunction timeMapFunction);

    void playFrames(String timelineName, int startFrame, int endFrame,
                    FusionFxPlaybackMode mode, float speed,
                    boolean triggerEvent, int delayFrames,
                    FusionFxTimeMapFunction timeMapFunction);

    void playWithName(String timelineName, String playbackName,
                      int startFrame, int endFrame,
                      FusionFxPlaybackMode mode, float speed,
                      boolean triggerEvent, int delayFrames,
                      FusionFxTimeMapFunction timeMapFunction);

    boolean isPlaying(String timelineName);

    void stop(String timelineName);
}
