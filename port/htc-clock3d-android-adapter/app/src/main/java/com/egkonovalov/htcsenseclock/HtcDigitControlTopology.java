package com.egkonovalov.htcsenseclock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reconstructs DigitControl's flattened M10 layer ranges. HTC's original
 * DigitControl requests four layers: bottom_0, bottom_1, top_0, top_1.
 * Hour/minute are distinguished by their source timeline suffix.
 */
public final class HtcDigitControlTopology {
    private static final String[] LAYERS={"bottom_0","bottom_1","top_0","top_1"};
    public static final class Layer {
        public final String name,offset,endOffset;
        public final Map<String,List<String>> timelineOffsets;
        private Layer(String name,String offset,String endOffset,Map<String,List<String>> source) {
            this.name=name; this.offset=offset; this.endOffset=endOffset;
            Map<String,List<String>> copy=new LinkedHashMap<>();
            for(Map.Entry<String,List<String>> e:source.entrySet())
                copy.put(e.getKey(),Collections.unmodifiableList(new ArrayList<>(e.getValue())));
            timelineOffsets=Collections.unmodifiableMap(copy);
        }
        public boolean hasTimeline(String name) {
            List<String> v=timelineOffsets.get(name); return v!=null&&!v.isEmpty();
        }
    }
    private final List<Layer> layers;
    private final String playbackTimelineOffset;
    private HtcDigitControlTopology(List<Layer> layers,String playbackTimelineOffset){
        this.layers=Collections.unmodifiableList(new ArrayList<>(layers));
        this.playbackTimelineOffset=playbackTimelineOffset;
    }
    public List<Layer> layers(){return layers;}
    /** Original DigitControl plays its tile_flip_anim descendant, not the outer flip_minute/hour group. */
    public String playbackTimelineOffset(){return playbackTimelineOffset;}

    /** A root is mandatory: flattened M10 names are reused between hour and minute. */
    public static HtcDigitControlTopology inspect(HtcM10SceneAssetLoader.Scene scene,String rootName) {
        if(scene==null||rootName==null) throw new IllegalArgumentException("scene and root are required");
        String suffix=rootName.endsWith("_minu")?"_minu":rootName.endsWith("_ho")?"_ho":null;
        if(suffix==null) throw new IllegalArgumentException("unsupported DigitControl root "+rootName);
        HtcM10SceneAssetLoader.Control root=scene.timeline(rootName);
        if(root==null) throw new IllegalStateException("missing DigitControl root "+rootName);
        String playbackOffset=playbackTimelineOffset(scene,rootName);
        List<HtcM10SceneAssetLoader.Control> ordered=new ArrayList<>(scene.controls);
        ordered.sort(Comparator.comparingLong(c->offset(c.offset)));
        List<HtcM10SceneAssetLoader.Control> layerRoots=new ArrayList<>();
        for(String name:LAYERS) {
            String expected="timeline."+name+suffix;
            HtcM10SceneAssetLoader.Control found=null;
            for(HtcM10SceneAssetLoader.Control c:ordered) if(expected.equals(c.name)) {
                if(found!=null) throw new IllegalStateException("duplicate "+expected);
                found=c;
            }
            if(found==null) throw new IllegalStateException("missing "+expected);
            layerRoots.add(found);
        }
        layerRoots.sort(Comparator.comparingLong(c->offset(c.offset)));
        long groupEnd=Long.MAX_VALUE;
        if("_minu".equals(suffix)) {
            HtcM10SceneAssetLoader.Control next=scene.timeline("timeline.flip_ho");
            if(next!=null) groupEnd=offset(next.offset);
        } else {
            for(HtcM10SceneAssetLoader.Control c:ordered)
                if(c.name.startsWith("Clock_weather_type") && offset(c.offset)>offset(root.offset)) {
                    groupEnd=offset(c.offset); break;
                }
        }
        List<Layer> result=new ArrayList<>();
        for(int i=0;i<layerRoots.size();i++) {
            HtcM10SceneAssetLoader.Control layer=layerRoots.get(i);
            long start=offset(layer.offset);
            long end=i+1<layerRoots.size()?offset(layerRoots.get(i+1).offset):groupEnd;
            end=Math.min(end,groupEnd);
            Map<String,List<String>> child=new LinkedHashMap<>();
            for(String key:new String[]{"timeline.first","timeline.second","timeline.center","timeline.am_pm"})
                child.put(key,new ArrayList<>());
            for(HtcM10SceneAssetLoader.Control c:ordered) {
                long at=offset(c.offset);
                if(at<=start||at>=end||!c.isTimeline()) continue;
                String role=role(c.name);
                if(child.containsKey(role)) child.get(role).add(c.offset);
            }
            String normalized=layer.name.substring("timeline.".length(),layer.name.length()-suffix.length());
            result.add(new Layer(normalized,layer.offset,hex(end),child));
        }
        return new HtcDigitControlTopology(result,playbackOffset);
    }

    /** Resolve the exact nested timeline selected by original DigitControl.mRoot. */
    public static String playbackTimelineOffset(HtcM10SceneAssetLoader.Scene scene,String rootName) {
        if(scene==null||rootName==null)throw new IllegalArgumentException("scene and root are required");
        String suffix=rootName.endsWith("_minu")?"_minu":rootName.endsWith("_ho")?"_ho":null;
        if(suffix==null)throw new IllegalArgumentException("unsupported DigitControl root "+rootName);
        HtcM10SceneAssetLoader.Control root=scene.timeline(rootName);
        if(root==null)throw new IllegalStateException("missing DigitControl root "+rootName);
        String playbackName="timeline.tile_flip_anim"+suffix;
        HtcM10SceneAssetLoader.Control playback=scene.timeline(playbackName);
        if(playback==null||!root.offset.equals(playback.parentOffset))
            throw new IllegalStateException("missing original DigitControl playback child "+playbackName
                    +" under "+rootName);
        return playback.offset;
    }

    private static String role(String name) {
        if(name.startsWith("timeline.fir")) return "timeline.first";
        if(name.startsWith("timeline.seco")) return "timeline.second";
        if(name.startsWith("timeline.cen")) return "timeline.center";
        if(name.startsWith("timeline.am_")) return "timeline.am_pm";
        return "";
    }
    public boolean hasCompleteLayerSet() {
        if(layers.size()!=4) return false;
        for(Layer layer:layers) {
            if(!one(layer,"timeline.first")||!one(layer,"timeline.second")) return false;
            List<String> center=layer.timelineOffsets.get("timeline.center");
            if(center!=null&&center.size()>1) return false;
            List<String> am=layer.timelineOffsets.get("timeline.am_pm");
            if(am!=null&&am.size()>1) return false;
        }
        return true;
    }
    private static boolean one(Layer layer,String key) {
        List<String> v=layer.timelineOffsets.get(key); return v!=null&&v.size()==1;
    }
    private static long offset(String value) {
        try{return Long.decode(value);}catch(Exception e){return Long.MAX_VALUE;}
    }
    private static String hex(long value){return "0x"+Long.toHexString(value);}
}
