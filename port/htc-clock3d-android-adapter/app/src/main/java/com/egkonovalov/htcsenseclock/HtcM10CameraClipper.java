package com.egkonovalov.htcsenseclock;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Sutherland-Hodgman clipping of textured vertices in homogeneous OpenGL clip
 * space. Each input vertex is [clipX, clipY, clipZ, clipW, sourceU, sourceV].
 * Texture coordinates are interpolated at clip-plane intersections, avoiding
 * the all-or-nothing loss of a quad that crosses the near/far or side planes.
 */
public final class HtcM10CameraClipper {
    private HtcM10CameraClipper() {}

    public static List<float[]> clip(float[][] vertices) {
        if (vertices == null || vertices.length < 3) return Collections.emptyList();
        List<float[]> polygon = new ArrayList<>();
        for (float[] vertex : vertices) {
            if (vertex == null || vertex.length != 6) {
                throw new IllegalArgumentException("each vertex must contain clip XYZW and UV");
            }
            for (float value : vertex) {
                if (!Float.isFinite(value)) return Collections.emptyList();
            }
            polygon.add(vertex.clone());
        }
        // OpenGL homogeneous clip volume: -w <= x,y,z <= w.
        for (int plane = 0; plane < 6 && !polygon.isEmpty(); plane++) {
            polygon = clipPlane(polygon, plane);
        }
        return polygon.size() < 3 ? Collections.emptyList() : polygon;
    }

    private static List<float[]> clipPlane(List<float[]> input, int plane) {
        List<float[]> output = new ArrayList<>();
        float[] previous = input.get(input.size() - 1);
        float previousDistance = distance(previous, plane);
        boolean previousInside = previousDistance >= 0f;
        for (float[] current : input) {
            float currentDistance = distance(current, plane);
            boolean currentInside = currentDistance >= 0f;
            if (currentInside != previousInside) {
                float denominator = previousDistance - currentDistance;
                if (denominator != 0f) {
                    float t = previousDistance / denominator;
                    float[] intersection = new float[6];
                    for (int i = 0; i < 6; i++)
                        intersection[i] = previous[i] + t * (current[i] - previous[i]);
                    output.add(intersection);
                }
            }
            if (currentInside) output.add(current.clone());
            previous = current;
            previousDistance = currentDistance;
            previousInside = currentInside;
        }
        return output;
    }

    private static float distance(float[] v, int plane) {
        switch (plane) {
            case 0: return v[0] + v[3]; // left
            case 1: return v[3] - v[0]; // right
            case 2: return v[1] + v[3]; // bottom
            case 3: return v[3] - v[1]; // top
            case 4: return v[2] + v[3]; // near
            default: return v[3] - v[2]; // far
        }
    }
}
