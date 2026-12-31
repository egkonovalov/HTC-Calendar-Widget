package com.egkonovalov.htcsenseclock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Exact DigitControl slot mapping recovered from HTC DigitControl constructor and setDigit(). */
public final class HtcDigitControlBinding {
    public static final class TileTimelines {
        public final String first,second,center,amPm;
        private TileTimelines(HtcDigitControlTopology.Layer layer) {
            first=unique(layer,"timeline.first",true);
            second=unique(layer,"timeline.second",true);
            center=unique(layer,"timeline.center",false);
            amPm=unique(layer,"timeline.am_pm",false);
        }
    }
    public static final class BoundSlot {
        public final int index;
        public final boolean incoming;
        public final HtcDigitLayoutState digits;
        public final String layerOffset;
        public final TileTimelines timelines;
        private BoundSlot(int index,HtcDigitSlotState.Slot slot,HtcDigitControlTopology.Layer layer) {
            this.index=index; incoming=slot.incoming; digits=slot.digits;
            layerOffset=layer.offset; timelines=new TileTimelines(layer);
        }
    }
    private final List<BoundSlot> slots;
    private HtcDigitControlBinding(List<BoundSlot> slots){this.slots=Collections.unmodifiableList(new ArrayList<>(slots));}
    public List<BoundSlot> slots(){return slots;}
    public BoundSlot slot(int i){return slots.get(i);}

    public void applyTo(HtcM10TimelineExecutor executor) { applyTo(executor,null); }
    public void applyOldTo(HtcM10TimelineExecutor executor) { applyTo(executor,Boolean.FALSE); }
    public void applyNewTo(HtcM10TimelineExecutor executor) { applyTo(executor,Boolean.TRUE); }

    private void applyTo(HtcM10TimelineExecutor executor,Boolean incomingFilter) {
        if(executor==null) throw new IllegalArgumentException("executor is required");
        for(BoundSlot slot:slots) {
            if(incomingFilter!=null&&slot.incoming!=incomingFilter.booleanValue())continue;
            executor.setFrameAtOffset(slot.timelines.first,slot.digits.tensFrame);
            executor.setFrameAtOffset(slot.timelines.second,slot.digits.onesFrame);
            if(slot.timelines.center!=null) {
                executor.setVisibleAtOffset(slot.timelines.first,slot.digits.showDoubleDigits);
                executor.setVisibleAtOffset(slot.timelines.second,slot.digits.showDoubleDigits);
                executor.setFrameAtOffset(slot.timelines.center,slot.digits.centerFrame);
                executor.setVisibleAtOffset(slot.timelines.center,slot.digits.showCenterDigit);
            }
        }
    }

    /** Original DigitControl.setAmPm(): -1 hides every AM/PM layer, 0=AM, 1=PM. */
    public Map<String,Float> amPmFrameOverrides(int amPm) {
        if(amPm < -1 || amPm > 1) throw new IllegalArgumentException("AM/PM must be -1, 0 or 1");
        Map<String,Float> result=new LinkedHashMap<>();
        if(amPm>=0) for(BoundSlot slot:slots)
            if(slot.timelines.amPm!=null) result.put(slot.timelines.amPm,(float)amPm);
        return Collections.unmodifiableMap(result);
    }

    public Map<String,Boolean> amPmVisibilityOverrides(int amPm) {
        if(amPm < -1 || amPm > 1) throw new IllegalArgumentException("AM/PM must be -1, 0 or 1");
        Map<String,Boolean> result=new LinkedHashMap<>();
        for(BoundSlot slot:slots)
            if(slot.timelines.amPm!=null) result.put(slot.timelines.amPm,amPm>=0);
        return Collections.unmodifiableMap(result);
    }

    public Map<String,Boolean> visibilityOverrides() { return visibilityOverrides(null); }
    public Map<String,Boolean> visibilityOverrides(boolean incoming) {
        return visibilityOverrides(Boolean.valueOf(incoming));
    }
    private Map<String,Boolean> visibilityOverrides(Boolean incomingFilter) {
        Map<String,Boolean> result=new LinkedHashMap<>();
        for(BoundSlot slot:slots) {
            if(incomingFilter!=null&&slot.incoming!=incomingFilter.booleanValue())continue;
            // Original DigitControl only toggles first/second visibility when
            // the optional center timeline exists. If absent, it leaves the
            // M10-authored visibility untouched.
            if(slot.timelines.center!=null) {
                result.put(slot.timelines.first,slot.digits.showDoubleDigits);
                result.put(slot.timelines.second,slot.digits.showDoubleDigits);
                result.put(slot.timelines.center,slot.digits.showCenterDigit);
            }
        }
        return Collections.unmodifiableMap(result);
    }
    public Map<String,Float> frameOverrides() { return frameOverrides(null); }
    public Map<String,Float> frameOverrides(boolean incoming) {
        return frameOverrides(Boolean.valueOf(incoming));
    }
    private Map<String,Float> frameOverrides(Boolean incomingFilter) {
        Map<String,Float> result=new LinkedHashMap<>();
        for(BoundSlot slot:slots) {
            if(incomingFilter!=null&&slot.incoming!=incomingFilter.booleanValue())continue;
            result.put(slot.timelines.first,(float)slot.digits.tensFrame);
            result.put(slot.timelines.second,(float)slot.digits.onesFrame);
            if(slot.timelines.center!=null) result.put(slot.timelines.center,(float)slot.digits.centerFrame);
        }
        return Collections.unmodifiableMap(result);
    }
    public static HtcDigitControlBinding bind(HtcM10SceneAssetLoader.Scene scene,HtcDigitSlotState state) {
        throw new IllegalArgumentException("DigitControl binding requires its root timeline name");
    }
    public static HtcDigitControlBinding bind(HtcM10SceneAssetLoader.Scene scene,HtcDigitSlotState state,
                                               String rootTimelineName) {
        if(scene==null||state==null) throw new IllegalArgumentException("scene and digit state are required");
        HtcDigitControlTopology topology=HtcDigitControlTopology.inspect(scene,rootTimelineName);
        if(!topology.hasCompleteLayerSet()) throw new IllegalStateException("incomplete digit layers under "+rootTimelineName);
        Map<String,HtcDigitControlTopology.Layer> byName=new LinkedHashMap<>();
        for(HtcDigitControlTopology.Layer layer:topology.layers()) byName.put(layer.name,layer);
        String[] names={"bottom_0","bottom_1","top_0","top_1"};
        List<BoundSlot> result=new ArrayList<>();
        for(int i=0;i<names.length;i++) {
            HtcDigitControlTopology.Layer layer=byName.get(names[i]);
            if(layer==null) throw new IllegalStateException("missing DigitControl layer "+names[i]);
            result.add(new BoundSlot(i,state.slot(i),layer));
        }
        return new HtcDigitControlBinding(result);
    }
    private static String unique(HtcDigitControlTopology.Layer layer,String name,boolean required) {
        List<String> values=layer.timelineOffsets.get(name);
        if(values==null||values.isEmpty()) {
            if(required) throw new IllegalStateException("missing "+name+" in "+layer.name);
            return null;
        }
        if(values.size()!=1) throw new IllegalStateException("ambiguous "+name+" in "+layer.name);
        return values.get(0);
    }
}
