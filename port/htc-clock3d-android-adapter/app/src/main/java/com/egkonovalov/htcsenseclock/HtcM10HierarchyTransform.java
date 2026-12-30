package com.egkonovalov.htcsenseclock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Resolves local M10 transforms through the recovered parent_offset chain. */
public final class HtcM10HierarchyTransform {
    private HtcM10HierarchyTransform() {}

    public static final class Point {
        public final float x,y,z;
        Point(float x,float y,float z){this.x=x;this.y=y;this.z=z;}
    }

    public static final class World {
        public final float x,y,z,scaleX,scaleY,scaleZ,opacity;
        public final float[] rotation;
        public final int layer;
        public final boolean visible,rotationResolved;
        World(float x,float y,float z,float sx,float sy,float sz,float opacity,float[] q,
              int layer,boolean visible,boolean rotationResolved) {
            this.x=x;this.y=y;this.z=z;this.scaleX=sx;this.scaleY=sy;this.scaleZ=sz;
            this.opacity=opacity;this.rotation=q;this.layer=layer;
            this.visible=visible;this.rotationResolved=rotationResolved;
        }
        public Point map(float x,float y,float z) {
            float[] rotated=rotate(rotation,x*scaleX,y*scaleY,z*scaleZ);
            return new Point(this.x+rotated[0],this.y+rotated[1],this.z+rotated[2]);
        }
    }

    public static World resolve(HtcM10SceneAssetLoader.Scene scene,
            HtcM10SceneAssetLoader.Control control,
            Map<String,HtcM10ControlFrame> frames) {
        if(scene==null||control==null) throw new IllegalArgumentException("scene and control required");
        List<HtcM10SceneAssetLoader.Control> chain=new ArrayList<>();
        HtcM10SceneAssetLoader.Control current=control;
        int guard=0;
        while(current!=null) {
            if(guard++>scene.controls.size()) throw new IllegalArgumentException("cyclic M10 parent chain");
            chain.add(current);
            String parentOffset=current.parentOffset;
            current=parentOffset==null?null:scene.controlAtOffset(parentOffset);
            if(parentOffset!=null && current==null)
                throw new IllegalArgumentException("M10 parent offset does not resolve: "+parentOffset);
        }
        Collections.reverse(chain);
        float x=0,y=0,z=0,sx=1,sy=1,sz=1,opacity=1;
        float[] rotation={0,0,0,1};
        int layer=0;
        boolean visible=true,rotationResolved=true;
        for(HtcM10SceneAssetLoader.Control node:chain) {
            HtcM10ControlFrame frame=frames==null?null:frames.get(node.offset);
            if(frame==null && frames!=null) frame=frames.get(node.name);
            if(frame==null) frame=defaultFrame(node);
            HtcM10RenderTransform local=HtcM10RenderTransform.resolve(node,frame);
            float localZ=component(node,frame,"Position",2,0f);
            float localScaleZ=component(node,frame,"Scale",2,1f);
            float[] translated=rotate(rotation,local.x*sx,local.y*sy,localZ*sz);
            x+=translated[0];y+=translated[1];z+=translated[2];
            sx*=local.scaleX;sy*=local.scaleY;sz*=localScaleZ;opacity*=local.opacity;
            visible &= local.visible;
            layer=Math.max(layer,local.layer);
            float[] localQ=quaternion(node,frame);
            if(localQ==null) {
                if(node.properties.containsKey("Rotation")) rotationResolved=false;
            } else rotation=multiply(rotation,localQ);
        }
        return new World(x,y,z,sx,sy,sz,opacity,rotation,layer,visible,rotationResolved);
    }

    private static HtcM10ControlFrame defaultFrame(HtcM10SceneAssetLoader.Control control) {
        java.util.Map<String,FusionFxTimeMapFunction> easing=new java.util.LinkedHashMap<>();
        for(java.util.Map.Entry<String,HtcM10SceneAssetLoader.Property> entry:control.properties.entrySet())
            if(entry.getValue().isAnimated()) easing.put(entry.getKey(),FusionFxTimeMapFunction.LINEAR);
        return HtcM10ControlFrame.evaluate(control,0f,easing);
    }

    /** Preserve the third XYZ component instead of silently flattening it. */
    private static float component(HtcM10SceneAssetLoader.Control node,
            HtcM10ControlFrame frame,String name,int index,float fallback) {
        HtcM10SceneAssetLoader.Property property=node.properties.get(name);
        if(property==null) return fallback;
        float value;
        if(property.isAnimated()) {
            if(frame==null) return fallback;
            float[] values=frame.floats(name);
            if(values.length<=index) return fallback;
            value=values[index];
        } else if(property.value instanceof org.json.JSONArray) {
            org.json.JSONArray values=(org.json.JSONArray)property.value;
            if(values.length()<=index) return fallback;
            value=(float)values.optDouble(index,Double.NaN);
        } else return fallback;
        if(!Float.isFinite(value)) throw new IllegalArgumentException("non-finite M10 "+name+" component");
        return value;
    }

    private static float[] quaternion(HtcM10SceneAssetLoader.Control node,HtcM10ControlFrame frame) {
        HtcM10SceneAssetLoader.Property property=node.properties.get("Rotation");
        if(property==null) return null;
        if(property.isAnimated()) {
            if(frame==null) return null;
            float[] q=frame.floats("Rotation");
            if(q.length!=4) return null;
            return normalize(q);
        }
        // Static three-component Rotation is retained as Euler data. Its HTC
        // axis/order convention is not assumed until verified against M10 samples.
        return null;
    }
    private static float[] normalize(float[] q) {
        double n=Math.sqrt(q[0]*q[0]+q[1]*q[1]+q[2]*q[2]+q[3]*q[3]);
        if(!(n>1e-8)||!Double.isFinite(n)) throw new IllegalArgumentException("invalid M10 quaternion");
        return new float[]{(float)(q[0]/n),(float)(q[1]/n),(float)(q[2]/n),(float)(q[3]/n)};
    }
    private static float[] multiply(float[] a,float[] b) {
        return normalize(new float[]{
            a[3]*b[0]+a[0]*b[3]+a[1]*b[2]-a[2]*b[1],
            a[3]*b[1]-a[0]*b[2]+a[1]*b[3]+a[2]*b[0],
            a[3]*b[2]+a[0]*b[1]-a[1]*b[0]+a[2]*b[3],
            a[3]*b[3]-a[0]*b[0]-a[1]*b[1]-a[2]*b[2]});
    }
    private static float[] rotate(float[] q,float x,float y,float z) {
        float tx=2f*(q[1]*z-q[2]*y),ty=2f*(q[2]*x-q[0]*z),tz=2f*(q[0]*y-q[1]*x);
        return new float[]{x+q[3]*tx+(q[1]*tz-q[2]*ty),
                y+q[3]*ty+(q[2]*tx-q[0]*tz),
                z+q[3]*tz+(q[0]*ty-q[1]*tx)};
    }
}
