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
        private final float[] matrix;
        public final int layer;
        public final boolean visible,rotationResolved;
        World(float x,float y,float z,float sx,float sy,float sz,float opacity,float[] q,
              float[] matrix,int layer,boolean visible,boolean rotationResolved) {
            this.x=x;this.y=y;this.z=z;this.scaleX=sx;this.scaleY=sy;this.scaleZ=sz;
            this.opacity=opacity;this.rotation=q;this.matrix=matrix;this.layer=layer;
            this.visible=visible;this.rotationResolved=rotationResolved;
        }
        /** Maps a local vertex through the complete parent*local transform chain. */
        public Point map(float x,float y,float z) {
            return new Point(matrix[0]*x+matrix[1]*y+matrix[2]*z+matrix[3],
                    matrix[4]*x+matrix[5]*y+matrix[6]*z+matrix[7],
                    matrix[8]*x+matrix[9]*y+matrix[10]*z+matrix[11]);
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
        float[] matrix=identity();
        int layer=0;
        boolean visible=true,rotationResolved=true;
        for(HtcM10SceneAssetLoader.Control node:chain) {
            HtcM10ControlFrame frame=frames==null?null:frames.get(node.offset);
            if(frame==null && frames!=null) frame=frames.get(node.name);
            if(frame==null) frame=defaultFrame(node);
            HtcM10RenderTransform local=HtcM10RenderTransform.resolve(node,frame);
            float localZ=component(node,frame,"Position",2,0f);
            float localScaleZ=component(node,frame,"Scale",2,1f);
            float[] localQ=quaternion(node,frame);
            if(localQ==null && node.properties.containsKey("Rotation")) rotationResolved=false;
            float[] localMatrix=localMatrix(localQ==null?new float[]{0,0,0,1}:localQ,
                    local.scaleX,local.scaleY,localScaleZ,local.x,local.y,localZ);
            matrix=multiply4(matrix,localMatrix);
            x=matrix[3];y=matrix[7];z=matrix[11];
            sx*=local.scaleX;sy*=local.scaleY;sz*=localScaleZ;opacity*=local.opacity;
            visible &= local.visible;
            layer=Math.max(layer,local.layer);
            if(localQ!=null) rotation=multiply(rotation,localQ);
        }
        return new World(x,y,z,sx,sy,sz,opacity,rotation,matrix,layer,visible,rotationResolved);
    }

    private static float[] identity() {
        return new float[]{1,0,0,0, 0,1,0,0, 0,0,1,0, 0,0,0,1};
    }
    /** Row-major affine matrix for T * R * S. */
    private static float[] localMatrix(float[] q,float sx,float sy,float sz,
            float tx,float ty,float tz) {
        float x=q[0],y=q[1],z=q[2],w=q[3];
        float xx=x*x,yy=y*y,zz=z*z,xy=x*y,xz=x*z,yz=y*z,wx=w*x,wy=w*y,wz=w*z;
        return new float[]{
            (1-2*(yy+zz))*sx, 2*(xy-wz)*sy, 2*(xz+wy)*sz, tx,
            2*(xy+wz)*sx, (1-2*(xx+zz))*sy, 2*(yz-wx)*sz, ty,
            2*(xz-wy)*sx, 2*(yz+wx)*sy, (1-2*(xx+yy))*sz, tz,
            0,0,0,1
        };
    }
    private static float[] multiply4(float[] a,float[] b) {
        float[] out=new float[16];
        for(int row=0;row<4;row++) for(int col=0;col<4;col++)
            for(int k=0;k<4;k++) out[row*4+col]+=a[row*4+k]*b[k*4+col];
        return out;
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
