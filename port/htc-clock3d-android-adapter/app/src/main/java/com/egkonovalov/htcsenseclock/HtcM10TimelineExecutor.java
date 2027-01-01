package com.egkonovalov.htcsenseclock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Java playback executor for the decoded M10 timeline model.
 *
 * This replaces the proprietary Fusion FX playback scheduler for the subset
 * needed by the clock: absolute frame sampling, descendant propagation,
 * stop/loop/ping-pong modes, marker lookup and completion callbacks.
 * The caller supplies a scheduler and a frame sink so tests are deterministic
 * and Android can choose an appropriate lifecycle-aware scheduler.
 */
public final class HtcM10TimelineExecutor implements FusionFxControlPort {
    public interface Scheduler {
        long nowMillis();
        void postDelayed(Runnable task, long delayMillis);
        void remove(Runnable task);
    }
    public interface FrameSink {
        void onFrame(String rootTimeline, float frame,
                     Map<String,HtcM10ControlFrame> controlFrames,
                     boolean completed, boolean triggerEvent);
    }
    public interface PlaybackListener {
        void onPlaybackComplete(String timelineName, boolean triggerEvent);
    }

    private final HtcM10SceneAssetLoader.Scene scene;
    private final Scheduler scheduler;
    private final FrameSink sink;
    private final List<PlaybackListener> listeners = new ArrayList<>();
    private final long frameDurationMs;
    private final Map<String,Float> manualFrames = new LinkedHashMap<>();
    private final Map<String,CharSequence> texts = new LinkedHashMap<>();
    private final Map<String,Boolean> visibility = new LinkedHashMap<>();
    private final Map<String,Playback> active = new LinkedHashMap<>();

    public HtcM10TimelineExecutor(HtcM10SceneAssetLoader.Scene scene,
            Scheduler scheduler, FrameSink sink, PlaybackListener listener,
            long frameDurationMs) {
        if (scene == null || scheduler == null || sink == null)
            throw new IllegalArgumentException("scene, scheduler and sink are required");
        if (frameDurationMs <= 0) throw new IllegalArgumentException("frameDurationMs must be positive");
        this.scene=scene; this.scheduler=scheduler; this.sink=sink;
        if (listener != null) listeners.add(listener);
        this.frameDurationMs=frameDurationMs;
    }

    @Override public boolean hasControl(String name) {
        return name!=null&&(scene.control(name)!=null||scene.controlAtOffset(name)!=null);
    }
    @Override public void setText(String name, CharSequence text) {
        if (hasControl(name)) texts.put(name, text);
    }
    @Override public void setVisible(String name, boolean visible) {
        if (hasControl(name)) visibility.put(name, visible);
    }
    @Override public void setFrame(String name, float frame) {
        if (!hasControl(name) || !Float.isFinite(frame)) return;
        manualFrames.put(name, frame);
        emit(name, frame, false, false);
    }

    /**
     * Reproduce FxScene.playMarker(): dispatch the marker to every timeline
     * in the child scene. The original HTC clock uses this scene-wide path
     * when ClockUtils.SUPPORT_TIMELINE is false.
     */
    public void playSceneMarker(String marker,FusionFxPlaybackMode mode,float speed,
            boolean trigger,int delay,FusionFxTimeMapFunction map) {
        if(marker==null)return;
        for(HtcM10SceneAssetLoader.Control control:scene.timelines())
            playMarkerOnControl(control.offset,control,marker,mode,speed,trigger,delay,map);
    }

    /** Stop every timeline currently running in this scene. */
    public void stopAll() {
        for(String key:new ArrayList<>(active.keySet())) stop(key);
    }
    /** Set a repeated-name timeline by its lossless M10 source offset. */
    public void setFrameAtOffset(String offset, float frame) {
        HtcM10SceneAssetLoader.Control control = scene.controlAtOffset(offset);
        if (control == null || !control.isTimeline() || !Float.isFinite(frame)) return;
        manualFrames.put(offset, frame);
        emit(offset, frame, false, false);
    }

    /** Visibility override keyed by source offset, avoiding repeated-name collisions. */
    public void setVisibleAtOffset(String offset, boolean visible) {
        if (scene.controlAtOffset(offset) != null) visibility.put(offset, visible);
    }

    public Boolean visibilityAtOffset(String offset) { return visibility.get(offset); }
    @Override public void playMarker(String name, String marker,
            FusionFxPlaybackMode mode, float speed, boolean trigger,
            int delay, FusionFxTimeMapFunction map) {
        HtcM10SceneAssetLoader.Control control=scene.timeline(name);
        if(control==null)return;
        playMarkerOnControl(name,control,marker,mode,speed,trigger,delay,map);
    }

    /** Play a marker on an exact source control, avoiding collisions between repeated M10 names. */
    public void playMarkerAtOffset(String offset,String marker,
            FusionFxPlaybackMode mode,float speed,boolean trigger,
            int delay,FusionFxTimeMapFunction map) {
        HtcM10SceneAssetLoader.Control control=scene.controlAtOffset(offset);
        if(control==null||!control.isTimeline())return;
        playMarkerOnControl(offset,control,marker,mode,speed,trigger,delay,map);
    }

    private void playMarkerOnControl(String key,HtcM10SceneAssetLoader.Control control,
            String marker,FusionFxPlaybackMode mode,float speed,boolean trigger,
            int delay,FusionFxTimeMapFunction map) {
        if(marker==null)return;
        for(HtcM10SceneAssetLoader.Marker item:control.markers) {
            if(markerMatches(control,item,marker)) {
                int endFrame=Integer.MAX_VALUE;
                for(HtcM10SceneAssetLoader.Marker next:control.markers)
                    if(isUsableMarkerBoundary(control,next)&&next.frame>item.frame&&next.frame<endFrame)
                        endFrame=next.frame;
                if(endFrame==Integer.MAX_VALUE) {
                    endFrame=lastDescendantFrame(control);
                    if(endFrame<=item.frame) {
                        if(mode==FusionFxPlaybackMode.LOOPING
                                ||mode==FusionFxPlaybackMode.PING_PONG)return;
                        endFrame=item.frame;
                    }
                }
                playFrames(key,item.frame,endFrame,mode,speed,trigger,delay,map);
                return;
            }
        }
    }
    /** The original M10 marker declares 10 chars but the payload only retains "position". */
    private static boolean markerMatches(HtcM10SceneAssetLoader.Control control,
            HtcM10SceneAssetLoader.Marker item,String requested) {
        if(item==null||requested==null)return false;
        if(!item.truncated)return requested.equals(item.name);
        return "timeline.weather_type".equals(control.name)&&item.frame==10
                &&"position".equals(item.name)&&"position_3".equals(requested);
    }

    private static boolean isUsableMarkerBoundary(HtcM10SceneAssetLoader.Control control,
            HtcM10SceneAssetLoader.Marker item) {
        return item!=null&&(!item.truncated
                ||("timeline.weather_type".equals(control.name)&&item.frame==10
                &&"position".equals(item.name)));
    }

    /** Last decoded keyframe among controls owned by this timeline. */
    private int lastDescendantFrame(HtcM10SceneAssetLoader.Control root) {
        int last=-1;
        for(HtcM10SceneAssetLoader.Control control:scene.controls) {
            if(!isDescendantOrSelf(control,root)) continue;
            for(HtcM10SceneAssetLoader.Property property:control.properties.values()) {
                HtcM10DecodedTrack track=property.track;
                if(track==null) continue;
                int[] frames=track.frames();
                if(frames.length>0) last=Math.max(last,frames[frames.length-1]);
            }
        }
        return last;
    }

    @Override public void playFrames(String name, int start, int end,
            FusionFxPlaybackMode mode, float speed, boolean trigger,
            int delay, FusionFxTimeMapFunction map) {
        HtcM10SceneAssetLoader.Control target=scene.controlAtOffset(name);
        if(target==null)target=scene.timeline(name);
        if(target==null||!target.isTimeline()||mode==null||map==null
                ||!Float.isFinite(speed)||speed<=0f||delay<0)return;
        stop(name);
        Playback playback=new Playback(name,start,end,mode,speed,trigger,map);
        active.put(name,playback);
        // Fusion applies the marker's first pose synchronously when playback
        // starts. Deferring this first sample to Handler.postDelayed() leaves
        // AppWidget RemoteViews with frame-zero opacity/visibility (most of
        // the HTC clock/weather scene is hidden there) until the process gets
        // another scheduling opportunity; widget broadcasts may return and
        // the process may be reclaimed before that callback runs.
        emit(name,start,false,false);
        if (start == end) {
            emit(name, start, true, trigger);
            finish(playback);
            return;
        }
        playback.startedAt=scheduler.nowMillis()+delay*frameDurationMs;
        playback.task=new Runnable() {
            @Override public void run() { tick(playback); }
        };
        scheduler.postDelayed(playback.task, delay*frameDurationMs);
    }
    @Override public void playWithName(String name, String playbackName,
            int start, int end, FusionFxPlaybackMode mode, float speed,
            boolean trigger, int delay, FusionFxTimeMapFunction map) {
        // Named playback definitions are not yet fully decoded. Refuse to
        // invent a range; use explicit frame playback only.
        if (playbackName == null || playbackName.isEmpty()) return;
        playFrames(name,start,end,mode,speed,trigger,delay,map);
    }
    @Override public boolean isPlaying(String name) { return active.containsKey(name); }
    @Override public void stop(String name) {
        Playback playback=active.remove(name);
        if (playback != null && playback.task != null) scheduler.remove(playback.task);
    }

    public void addPlaybackListener(PlaybackListener listener) {
        if (listener != null && !listeners.contains(listener)) listeners.add(listener);
    }

    public CharSequence text(String controlName) { return texts.get(controlName); }
    public Boolean visibility(String controlName) { return visibility.get(controlName); }
    public Map<String,Float> manualFrames() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(manualFrames));
    }

    private void tick(Playback p) {
        if (active.get(p.name) != p) return;
        long elapsed=Math.max(0L,scheduler.nowMillis()-p.startedAt);
        float distance=Math.abs(p.end-p.start);
        float progress=Math.min(1f, elapsed*p.speed/(distance*frameDurationMs));
        float eased=FusionFxTimeMap.map(p.map,progress);
        float frame=p.start+(p.end-p.start)*eased;
        emit(p.name,frame,false,false);
        if (progress >= 1f) {
            if (p.mode == FusionFxPlaybackMode.LOOPING || p.mode == FusionFxPlaybackMode.PING_PONG) {
                if (p.mode == FusionFxPlaybackMode.LOOPING) {
                    // A looping Fusion timeline restarts from its first frame.
                    // Emit that boundary explicitly; otherwise the next scheduled
                    // sample begins one frame into the new cycle and the first
                    // pose is skipped on every repeat.
                    emit(p.name, p.start, false, false);
                } else {
                    p.reverse = !p.reverse;
                    int tmp=p.start; p.start=p.end; p.end=tmp;
                }
                p.startedAt=scheduler.nowMillis();
                p.task=new Runnable(){ @Override public void run(){ tick(p); } };
                scheduler.postDelayed(p.task,frameDurationMs);
            } else {
                emit(p.name,p.end,true,p.trigger);
                finish(p);
            }
        } else {
            p.task=new Runnable(){ @Override public void run(){ tick(p); } };
            scheduler.postDelayed(p.task,frameDurationMs);
        }
    }

    private void finish(Playback p) {
        active.remove(p.name);
        if (p.trigger) {
            for (PlaybackListener callback : new ArrayList<>(listeners))
                callback.onPlaybackComplete(p.name,true);
        }
    }

    private void emit(String rootName,float frame,boolean completed,boolean event) {
        HtcM10SceneAssetLoader.Control root=scene.controlAtOffset(rootName);
        if (root == null) root=scene.control(rootName);
        if (root == null) return;
        Map<String,HtcM10ControlFrame> evaluated=new LinkedHashMap<>();
        for (HtcM10SceneAssetLoader.Control control:scene.controls) {
            if (!isDescendantOrSelf(control,root)) continue;
            Map<String,FusionFxTimeMapFunction> easing=new LinkedHashMap<>();
            for (Map.Entry<String,HtcM10SceneAssetLoader.Property> property:control.properties.entrySet())
                if (property.getValue().isAnimated()) easing.put(property.getKey(),FusionFxTimeMapFunction.fromNativeValue(0));
            try {
                evaluated.put(control.offset,HtcM10ControlFrame.evaluate(control,frame,easing));
            } catch (IllegalArgumentException ignored) {
                // Truncated/incomplete tracks are intentionally not fabricated.
            }
        }
        sink.onFrame(rootName,frame,Collections.unmodifiableMap(evaluated),completed,event);
    }

    private boolean isDescendantOrSelf(HtcM10SceneAssetLoader.Control child,
            HtcM10SceneAssetLoader.Control root) {
        HtcM10SceneAssetLoader.Control current=child;
        int guard=0;
        while(current!=null&&guard++<=scene.controls.size()) {
            if(current.offset.equals(root.offset)) return true;
            // The M10 export often omits parent_offset on visual records while
            // retaining the authoritative reverse edge in the owner's
            // child_offsets list. Use that recovered ownership graph for every
            // timeline (including weather/info/forecast), not only clock digits.
            // The decoded reverse ownership list (child_offsets) is the
            // authoritative edge for flattened M10 exports. Some records
            // retain a parent_offset that resolves to a scene container or
            // stale intermediate node, so checking parent_offset first can
            // strand the walk before it reaches the owning timeline.
            HtcM10SceneAssetLoader.Control ancestor=
                    HtcM10HierarchyTransform.inferredParent(scene,current);
            if(ancestor==null && current.parentOffset!=null)
                ancestor=scene.controlAtOffset(current.parentOffset);
            current=ancestor;
        }
        // The recovered HTC clock scene is a flattened Fusion record stream.
        // Its known DigitControl roots delimit the original source ranges.
        long start=decodeOffset(root.offset), target=decodeOffset(child.offset);
        long end=Long.MAX_VALUE;
        String scopeName=root.name;
        // Keep the fallback deliberately limited to the two verified clock
        // DigitControl roots; never widen unrelated weather/container timelines.
        // HTC DigitControl actually plays the nested tile_flip_anim timeline,
        // while the M10 export flattens its sprite/text descendants and drops
        // their parent offsets. Recover that nested timeline's enclosing
        // flip_minu/flip_ho source range before sampling the animated pose.
        if("timeline.tile_flip_anim_minu".equals(scopeName)) scopeName="timeline.flip_minu";
        else if("timeline.tile_flip_anim_ho".equals(scopeName)) scopeName="timeline.flip_ho";
        if("timeline.flip_minu".equals(scopeName)) {
            HtcM10SceneAssetLoader.Control outer=scene.timeline(scopeName);
            HtcM10SceneAssetLoader.Control hour=scene.timeline("timeline.flip_ho");
            if(outer==null||target<decodeOffset(outer.offset)) return false;
            if(hour!=null) end=decodeOffset(hour.offset);
        } else if("timeline.flip_ho".equals(scopeName)) {
            HtcM10SceneAssetLoader.Control outer=scene.timeline(scopeName);
            if(outer==null||target<decodeOffset(outer.offset)) return false;
            for(HtcM10SceneAssetLoader.Control candidate:scene.controls)
                if(candidate.name.startsWith("Clock_weather_type")
                        &&decodeOffset(candidate.offset)>start)
                    end=Math.min(end,decodeOffset(candidate.offset));
        } else {
            return false;
        }
        return target>=start&&target<end;
    }
    private static long decodeOffset(String value) {
        try{return Long.decode(value);}catch(Exception ignored){return Long.MAX_VALUE;}
    }

    private static final class Playback {
        final String name;
        int start,end;
        final FusionFxPlaybackMode mode;
        final float speed;
        final boolean trigger;
        final FusionFxTimeMapFunction map;
        long startedAt;
        boolean reverse;
        Runnable task;
        Playback(String name,int start,int end,FusionFxPlaybackMode mode,float speed,
                 boolean trigger,FusionFxTimeMapFunction map) {
            this.name=name; this.start=start; this.end=end; this.mode=mode;
            this.speed=speed; this.trigger=trigger; this.map=map;
        }
    }
}
