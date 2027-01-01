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
        /** Inverse of map(): converts a scene-space point into this control's local space. */
        public Point unmap(float x,float y,float z) {
            float px=x-matrix[3], py=y-matrix[7], pz=z-matrix[11];
            float a=matrix[0], b=matrix[1], c=matrix[2];
            float d=matrix[4], e=matrix[5], f=matrix[6];
            float g=matrix[8], h=matrix[9], i=matrix[10];
            float c00=e*i-f*h, c01=c*h-b*i, c02=b*f-c*e;
            float c10=f*g-d*i, c11=a*i-c*g, c12=c*d-a*f;
            float c20=d*h-e*g, c21=b*g-a*h, c22=a*e-b*d;
            float determinant=a*c00+b*c10+c*c20;
            if (!Float.isFinite(determinant) || Math.abs(determinant)<1.0e-8f)
                throw new IllegalStateException("M10 world transform is not invertible");
            return new Point((c00*px+c01*py+c02*pz)/determinant,
                    (c10*px+c11*py+c12*pz)/determinant,
                    (c20*px+c21*py+c22*pz)/determinant);
        }
    }

    public static World resolve(HtcM10SceneAssetLoader.Scene scene,
            HtcM10SceneAssetLoader.Control control,
            Map<String,HtcM10ControlFrame> frames) {
        return resolve(scene,control,frames,null);
    }

    /** Resolve the authored hierarchy while applying runtime visibility toggles. */
    public static World resolve(HtcM10SceneAssetLoader.Scene scene,
            HtcM10SceneAssetLoader.Control control,
            Map<String,HtcM10ControlFrame> frames,Map<String,Boolean> visibilityOverrides) {
        if(scene==null||control==null) throw new IllegalArgumentException("scene and control required");
        // Several original HTC M10 v14 exports omit parent_offset on image/text
        // records even though the owning timeline's child_offsets still lists
        // them. Rebuild that lost edge before falling back to the older
        // digit-only source-range reconstruction.
        List<HtcM10SceneAssetLoader.Control> chain=recoveredChain(scene,control);
        float x=0,y=0,z=0,sx=1,sy=1,sz=1,opacity=1;
        float[] rotation={0,0,0,1};
        float[] matrix=identity();
        int layer=0;
        boolean visible=true,rotationResolved=true;
        for(HtcM10SceneAssetLoader.Control node:chain) {
            HtcM10ControlFrame frame=frames==null?null:frames.get(node.offset);
            if(frame==null&&frames!=null) frame=frames.get(node.name);
            if(frame==null) frame=defaultFrame(node);
            HtcM10RenderTransform local=HtcM10RenderTransform.resolve(node,frame);
            float localZ=component(node,frame,"Position",2,0f);
            float localScaleZ=component(node,frame,"Scale",2,1f);
            float pivotX=component(node,frame,"PivotPosition",0,0f);
            float pivotY=component(node,frame,"PivotPosition",1,0f);
            float pivotZ=component(node,frame,"PivotPosition",2,0f);
            float[] localQ=quaternion(node,frame);
            if(localQ==null) {
                localQ=new float[]{0,0,0,1};
                if(hasUnresolvedRotation(node)) rotationResolved=false;
            }
            float[] rotatedPivot=rotate(localQ,pivotX*local.scaleX,
                    pivotY*local.scaleY,pivotZ*localScaleZ);
            float tx=local.x+rotatedPivot[0];
            float ty=local.y+rotatedPivot[1];
            float tz=localZ+rotatedPivot[2];
            float[] localMatrix=localMatrix(localQ,local.scaleX,local.scaleY,
                    localScaleZ,tx,ty,tz);
            matrix=multiply4(matrix,localMatrix);
            x=matrix[3];y=matrix[7];z=matrix[11];
            sx*=local.scaleX;sy*=local.scaleY;sz*=localScaleZ;
            opacity*=local.opacity;
            Boolean visibilityOverride=visibilityOverrides==null?null:visibilityOverrides.get(node.offset);
            visible &= visibilityOverride==null?local.visible:visibilityOverride.booleanValue();
            layer=Math.max(layer,local.layer);
            rotation=multiply(rotation,localQ);
        }
        return new World(x,y,z,sx,sy,sz,opacity,rotation,matrix,layer,visible,rotationResolved);
    }

    private static List<HtcM10SceneAssetLoader.Control> recoveredChain(
            HtcM10SceneAssetLoader.Scene scene,HtcM10SceneAssetLoader.Control control) {
        List<HtcM10SceneAssetLoader.Control> chain=new ArrayList<>();
        HtcM10SceneAssetLoader.Control current=control;
        int guard=0;
        boolean inferredFirstParent=false;
        while(current!=null) {
            if(guard++>scene.controls.size())
                throw new IllegalArgumentException("cyclic M10 parent/child links");
            chain.add(current);
            // Prefer the reverse child_offsets ownership edge. In the
            // flattened HTC export parent_offset may still resolve, but can
            // point at a non-owning/stale container and hide the true timeline
            // ancestor. Fall back to parent_offset only when no owner exists.
            HtcM10SceneAssetLoader.Control parent=inferredParent(scene,current);
            if(parent!=null) {
                if(chain.size()==1) inferredFirstParent=true;
            } else if(current.parentOffset!=null) {
                parent=scene.controlAtOffset(current.parentOffset);
                if(parent==null)
                    throw new IllegalArgumentException(
                            "M10 parent offset does not resolve: "+current.parentOffset);
            } else {
                break;
            }
            current=parent;
        }
        if(!inferredFirstParent) {
            // Some M10 v14 records retain a parent_offset that resolves to a
            // stale/non-owning container. A missing reverse child_offsets edge
            // must not make that stale pointer authoritative for the flattened
            // clock digit stream. Prefer the verified source-range reconstruction
            // whenever it identifies a real clock layer; otherwise preserve the
            // ordinary explicit parent chain for unrelated scene controls.
            List<HtcM10SceneAssetLoader.Control> flattened=flattenedChain(scene,control);
            if(flattened.size()>1) return flattened;
        }
        Collections.reverse(chain);
        return chain;
    }

    /** Finds the unique owner whose decoded child_offsets contains this record. */
    static HtcM10SceneAssetLoader.Control inferredParent(
            HtcM10SceneAssetLoader.Scene scene,HtcM10SceneAssetLoader.Control child) {
        HtcM10SceneAssetLoader.Control found=null;
        for(HtcM10SceneAssetLoader.Control candidate:scene.controls) {
            if(!candidate.childOffsets.contains(child.offset)) continue;
            if(found!=null && !found.offset.equals(candidate.offset))
                throw new IllegalArgumentException("ambiguous M10 parent for child "+child.offset);
            found=candidate;
        }
        return found;
    }

    private static List<HtcM10SceneAssetLoader.Control> explicitChain(
            HtcM10SceneAssetLoader.Scene scene,HtcM10SceneAssetLoader.Control control) {
        List<HtcM10SceneAssetLoader.Control> chain=new ArrayList<>();
        HtcM10SceneAssetLoader.Control current=control;
        int guard=0;
        while(current!=null) {
            if(guard++>scene.controls.size()) throw new IllegalArgumentException("cyclic M10 parent chain");
            chain.add(current);
            String parent=current.parentOffset;
            current=parent==null?null:scene.controlAtOffset(parent);
            if(parent!=null&&current==null)
                throw new IllegalArgumentException("M10 parent offset does not resolve: "+parent);
        }
        Collections.reverse(chain);
        return chain;
    }

    /**
     * The clock/weather M10 is a flattened record stream with no parent_offset.
     * Rebuild only the verified DigitControl chain from the known root/layer,
     * tile-flip, first/second and sprite source ranges.
     */
    private static List<HtcM10SceneAssetLoader.Control> flattenedChain(
            HtcM10SceneAssetLoader.Scene scene,HtcM10SceneAssetLoader.Control target) {
        List<HtcM10SceneAssetLoader.Control> result=new ArrayList<>();
        long at=offset(target.offset);
        HtcM10SceneAssetLoader.Control hourRoot=scene.timeline("timeline.flip_ho");
        String suffix=hourRoot!=null&&at>=offset(hourRoot.offset)?"_ho":"_minu";
        String rootName="_ho".equals(suffix)?"timeline.flip_ho":"timeline.flip_minu";
        HtcM10SceneAssetLoader.Control root=scene.timeline(rootName);
        if(root==null||at<offset(root.offset)) return Collections.singletonList(target);
        long groupEnd=groupEnd(scene,suffix,root);
        if(at>=groupEnd) return Collections.singletonList(target);

        HtcM10SceneAssetLoader.Control layer=null;
        for(HtcM10SceneAssetLoader.Control c:scene.controls) {
            if(!isLayerName(c.name,suffix)) continue;
            long candidate=offset(c.offset);
            if(candidate<=at&&(layer==null||candidate>offset(layer.offset))) layer=c;
        }
        if(layer==null) return Collections.singletonList(target);
        long layerEnd=layerEnd(scene,layer,suffix,groupEnd);
        if(at>=layerEnd) return Collections.singletonList(target);

        HtcM10SceneAssetLoader.Control first=null,second=null;
        for(HtcM10SceneAssetLoader.Control c:scene.controls) {
            long candidate=offset(c.offset);
            if(candidate<=offset(layer.offset)||candidate>=layerEnd) continue;
            if(c.name.startsWith("timeline.fir")&&candidate<=at
                    &&(first==null||candidate>offset(first.offset))) first=c;
            if(c.name.startsWith("timeline.seco")&&candidate<=at
                    &&(second==null||candidate>offset(second.offset))) second=c;
        }
        HtcM10SceneAssetLoader.Control digit=second!=null?second:first;

        HtcM10SceneAssetLoader.Control tileFlip=null;
        long firstChild=Long.MAX_VALUE;
        for(HtcM10SceneAssetLoader.Control c:scene.controls) {
            long candidate=offset(c.offset);
            if(candidate>offset(layer.offset)&&candidate<layerEnd
                    &&(c.name.startsWith("timeline.fir")||c.name.startsWith("timeline.seco")))
                firstChild=Math.min(firstChild,candidate);
        }
        for(HtcM10SceneAssetLoader.Control c:scene.controls) {
            long candidate=offset(c.offset);
            if(candidate<=offset(layer.offset)||candidate>=firstChild||candidate>at) continue;
            if(!("tile_all_".equals(c.name)||"til".equals(c.name))) continue;
            if(!c.properties.containsKey("Rotation")&&!c.properties.containsKey("Opacity")) continue;
            if(tileFlip==null||candidate>offset(tileFlip.offset)) tileFlip=c;
        }

        addUnique(result,root);
        addUnique(result,layer);
        if(tileFlip!=null&&tileFlip!=target) addUnique(result,tileFlip);
        if(digit!=null&&digit!=target) addUnique(result,digit);
        addUnique(result,target);
        return result;
    }

    private static void addUnique(List<HtcM10SceneAssetLoader.Control> chain,
            HtcM10SceneAssetLoader.Control control) {
        if(control!=null&&(chain.isEmpty()
                ||!chain.get(chain.size()-1).offset.equals(control.offset))) chain.add(control);
    }
    private static boolean isLayerName(String name,String suffix) {
        return name!=null&&name.matches("timeline\\.(bottom_[01]|top_[01])"
                +java.util.regex.Pattern.quote(suffix));
    }
    private static long groupEnd(HtcM10SceneAssetLoader.Scene scene,String suffix,
            HtcM10SceneAssetLoader.Control root) {
        if("_minu".equals(suffix)) {
            HtcM10SceneAssetLoader.Control hour=scene.timeline("timeline.flip_ho");
            return hour==null?Long.MAX_VALUE:offset(hour.offset);
        }
        long end=Long.MAX_VALUE;
        for(HtcM10SceneAssetLoader.Control c:scene.controls)
            if(c.name.startsWith("Clock_weather_type")&&offset(c.offset)>offset(root.offset))
                end=Math.min(end,offset(c.offset));
        return end;
    }
    private static long layerEnd(HtcM10SceneAssetLoader.Scene scene,
            HtcM10SceneAssetLoader.Control layer,String suffix,long groupEnd) {
        long end=groupEnd;
        for(HtcM10SceneAssetLoader.Control c:scene.controls)
            if(isLayerName(c.name,suffix)&&offset(c.offset)>offset(layer.offset))
                end=Math.min(end,offset(c.offset));
        return end;
    }
    private static long offset(String value) {
        try{return Long.decode(value);}catch(Exception ignored){return Long.MAX_VALUE;}
    }
    private static boolean hasUnresolvedRotation(HtcM10SceneAssetLoader.Control node) {
        HtcM10SceneAssetLoader.Property property=node.properties.get("Rotation");
        if(property==null||property.isAnimated()) return false;
        if(property.value instanceof org.json.JSONArray) {
            org.json.JSONArray a=(org.json.JSONArray)property.value;
            if(a.length()==3) return a.optDouble(0,0)!=0||a.optDouble(1,0)!=0||a.optDouble(2,0)!=0;
        }
        return false;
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
        if(property.value instanceof org.json.JSONArray) {
            org.json.JSONArray e=(org.json.JSONArray)property.value;
            if(e.length()==4) {
                float[] q=new float[]{
                    (float)e.optDouble(0,Double.NaN),(float)e.optDouble(1,Double.NaN),
                    (float)e.optDouble(2,Double.NaN),(float)e.optDouble(3,Double.NaN)};
                if(!Float.isFinite(q[0])||!Float.isFinite(q[1])
                        ||!Float.isFinite(q[2])||!Float.isFinite(q[3])) return null;
                return normalize(q);
            }
            if(e.length()==3 && e.optDouble(0,0)==0 && e.optDouble(1,0)==0 && e.optDouble(2,0)==0)
                return new float[]{0,0,0,1};
        }
        // Non-zero static Euler order remains unknown; preserve the node but do not invent it.
        return null;
    }
    private static float[] identity() {
        return new float[]{1,0,0,0, 0,1,0,0, 0,0,1,0, 0,0,0,1};
    }

    /** Row-major affine matrix for each local T * R * S transform. */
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
