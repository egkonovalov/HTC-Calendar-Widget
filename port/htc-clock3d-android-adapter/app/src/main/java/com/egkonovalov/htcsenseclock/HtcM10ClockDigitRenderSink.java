package com.egkonovalov.htcsenseclock;

import android.content.res.AssetManager;
import android.graphics.Bitmap;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Joins the recovered DigitControl playback callbacks to the M10 textured
 * scene renderer. The sink accumulates sampled frames by source offset and
 * carries each old/new digit layer's visibility into the final Canvas pass.
 */
public final class HtcM10ClockDigitRenderSink implements HtcClockDigitPlaybackController.Sink {
    public interface RenderListener { void onFrameAvailable(); }
    private RenderListener renderListener;
    public synchronized void setRenderListener(RenderListener listener) { this.renderListener=listener; }
    private void invalidate() { RenderListener listener=renderListener; if (listener!=null) listener.onFrameAvailable(); }

    private final AssetManager assets;
    private final HtcM10TextureAssetLoader textureLoader;
    private final HtcM10SceneAssetLoader.Scene scene;
    private final int widthPx, heightPx;
    private final float density;
    private final boolean landscape;
    private final HtcM10CanvasRenderer.Style fittedSceneStyle;
    private final HtcM10CameraMatrices sceneCamera;
    private final HtcM10SceneAssetLoader.Control weatherHitbox;
    private final HtcM10SceneAssetLoader.Control weatherMask;
    private final Map<String,String> textByControl;
    private HtcM10SceneAssetLoader.Scene conditionScene;
    private final Map<String,HtcM10ControlFrame> frames = new LinkedHashMap<>();
    private final Map<String,HtcM10ControlFrame> conditionFrames = new LinkedHashMap<>();
    private final Map<String,Float> digitFrames = new LinkedHashMap<>();
    private final Map<String,Boolean> visibility = new LinkedHashMap<>();
    private HtcDigitControlBinding hourBinding;
    private int completedHour, completedMinute;

    public HtcM10ClockDigitRenderSink(AssetManager assets,
            HtcM10SceneAssetLoader.Scene scene, int widthPx, int heightPx,
            float density, boolean landscape, Map<String,String> textByControl,
            int initialHour, int initialMinute) {
        if (scene == null || widthPx <= 0 || heightPx <= 0
                || !Float.isFinite(density) || density <= 0f)
            throw new IllegalArgumentException("valid scene and viewport are required");
        this.assets=assets;
        HtcM10TextureAssetLoader loadedTextures=null;
        if(assets!=null) {
            try { loadedTextures=HtcM10TextureAssetLoader.open(assets); }
            catch(java.io.IOException | org.json.JSONException missingTextureMap) { /* Keep text labels available. */ }
        }
        this.textureLoader=loadedTextures;
        this.scene=scene; this.widthPx=widthPx; this.heightPx=heightPx;
        this.density=density; this.landscape=landscape;
        this.fittedSceneStyle=HtcM10CanvasRenderer.fittedStyleForScene(
                scene,widthPx,heightPx,density,landscape);
        this.sceneCamera=new HtcM10CameraMatrices(HtcM10DeviceCameraSetup.create(widthPx,heightPx));
        this.weatherHitbox=scene.control(ClockWeatherControlNames.WEATHER_HITBOX);
        HtcM10SceneAssetLoader.Control foundMask=null;
        if(this.weatherHitbox!=null) for(HtcM10SceneAssetLoader.Control control:scene.controls)
            if(control.isMask()&&this.weatherHitbox.offset.equals(control.parentOffset)){foundMask=control;break;}
        this.weatherMask=foundMask;        this.textByControl=new LinkedHashMap<>(
                textByControl == null ? Collections.emptyMap() : textByControl);
        if (initialHour < 0 || initialHour > 23 || initialMinute < 0 || initialMinute > 59)
            throw new IllegalArgumentException("initial time must be 24-hour time");
        completedHour=initialHour; completedMinute=initialMinute;
        applyDigitState("minute",new HtcDigitFlipSequence.Step(initialMinute,initialMinute,0,1.0f,60));
        applyDigitState("hour",new HtcDigitFlipSequence.Step(initialHour,initialHour,0,1.0f,24));
    }

    public synchronized void setTextLabel(String controlName,String value) {
        if(controlName==null||value==null)return;
        textByControl.put(controlName,value);
        invalidate();
    }

    /** Mirrors FxTextLabel.setVisibility() from the original HTC WeatherView. */
    public synchronized void setControlVisible(String controlName,boolean visible) {
        if(controlName==null)return;
        HtcM10SceneAssetLoader.Control control=scene.control(controlName);
        if(control!=null) {
            visibility.put(control.offset,visible);
            invalidate();
        }
    }

    public synchronized void setConditionScene(HtcM10SceneAssetLoader.Scene scene) {
        conditionScene=scene;
        invalidate();
    }

    @Override public synchronized void onDigitStep(String component,
            HtcDigitFlipSequence.Step step) {
        // Original DigitControl sets old slots 1 and 2 before resetting mRoot.
        applyDigitState(component,step,Boolean.FALSE);
    }

    @Override public synchronized void onDigitFlipStart(String component,
            HtcDigitFlipSequence.Step step) {
        // New slots 0 and 3 are assigned only after the frame-zero reset.
        applyDigitState(component,step,Boolean.TRUE);
    }

    private void applyDigitState(String component,HtcDigitFlipSequence.Step step) {
        applyDigitState(component,step,null);
    }

    private void applyDigitState(String component,HtcDigitFlipSequence.Step step,Boolean incoming) {
        String root="hour".equals(component)
                ? ClockWeatherControlNames.HOUR_FLIP_TIMELINE
                : ClockWeatherControlNames.MINUTE_FLIP_TIMELINE;
        HtcDigitControlBinding binding=HtcDigitControlBinding.bind(scene,step.slotState(),root);
        if("hour".equals(component)) hourBinding=binding;
        if(incoming==null) {
            visibility.putAll(binding.visibilityOverrides());
            digitFrames.putAll(binding.frameOverrides());
        } else {
            visibility.putAll(binding.visibilityOverrides(incoming.booleanValue()));
            digitFrames.putAll(binding.frameOverrides(incoming.booleanValue()));
        }
        invalidate();
    }

    @Override public synchronized void onAmPmChanged(int amPm) {
        if(hourBinding==null) return;
        digitFrames.putAll(hourBinding.amPmFrameOverrides(amPm));
        visibility.putAll(hourBinding.amPmVisibilityOverrides(amPm));
        invalidate();
    }

    @Override public synchronized void onTimelineFrame(String timeline, float frame,
            Map<String,HtcM10ControlFrame> controls, boolean completed, boolean triggerEvent) {
        if (controls != null) frames.putAll(controls);
        invalidate();
    }

    public synchronized void setConditionSceneFrames(
            Map<String,HtcM10ControlFrame> controls) {
        if(controls!=null) conditionFrames.putAll(controls);
        invalidate();
    }

    public synchronized void onConditionContainerFrame(
            Map<String,HtcM10ControlFrame> controls) {
        if(controls!=null) frames.putAll(controls);
        invalidate();
    }

    @Override public synchronized void onDigitComplete(String component, int value) {
        if ("hour".equals(component)) completedHour=value;
        else if ("minute".equals(component)) completedMinute=value;
        invalidate();
    }

    /** Reports missing image textures before the first frame is published. */
    public synchronized java.util.List<String> missingTextureControls() {
        if (textureLoader == null)
            return java.util.Collections.singletonList("htc_textures/texture-map.json");
        return textureLoader.missingTextureControls(scene);
    }

    /** Renders the latest sampled original M10 pose, including digit texture frames. */
    public synchronized Bitmap render() {
        return HtcM10CanvasRenderer.renderClockWeatherScene(assets, scene,
                widthPx, heightPx, density, landscape, textByControl,
                new LinkedHashMap<>(frames), new LinkedHashMap<>(visibility),
                new LinkedHashMap<>(digitFrames),conditionScene,
                new LinkedHashMap<>(conditionFrames),textureLoader);
    }

    /** Pixel bounds of the original weather hitbox mask, using the same fitted scene and camera as render(). */
    public synchronized HtcM10SceneHitTester.Bounds weatherHitboxBounds() {
        if(weatherHitbox==null||weatherMask==null||fittedSceneStyle==null)return null;
        Map<String,HtcM10ControlFrame> hitboxFrames=frames;
        if(!frames.containsKey(weatherHitbox.offset)&&!frames.containsKey(weatherHitbox.name)) {
            Map<String,FusionFxTimeMapFunction> easing=new LinkedHashMap<>();
            for(Map.Entry<String,HtcM10SceneAssetLoader.Property> entry:weatherHitbox.properties.entrySet())
                if(entry.getValue().isAnimated())easing.put(entry.getKey(),FusionFxTimeMapFunction.LINEAR);
            hitboxFrames=new LinkedHashMap<>(frames);
            hitboxFrames.put(weatherHitbox.offset,HtcM10ControlFrame.evaluate(weatherHitbox,31f,easing));
        }
        return HtcM10SceneHitTester.screenBoundsForMask(scene,weatherMask,hitboxFrames,31f,sceneCamera,
                fittedSceneStyle.pixelsPerM10Unit,fittedSceneStyle.originX,fittedSceneStyle.originY);
    }
    public synchronized int completedHour() { return completedHour; }
    public synchronized int completedMinute() { return completedMinute; }
    public synchronized Map<String,HtcM10ControlFrame> sampledFrames() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(frames));
    }
    public synchronized Map<String,Float> digitFrameOverrides() { return Collections.unmodifiableMap(new LinkedHashMap<>(digitFrames)); }
    public synchronized Map<String,Boolean> visibilityOverrides() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(visibility));
    }
}
