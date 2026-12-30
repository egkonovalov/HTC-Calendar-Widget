package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import static org.junit.Assert.*;

public class FusionFxTimeMapTest {
    @Test public void everyNativeCurveHasExactEndpoints() {
        for (FusionFxTimeMapFunction function : FusionFxTimeMapFunction.values()) {
            assertEquals(function.name(), 0f, FusionFxTimeMap.map(function, 0f), 0f);
            assertEquals(function.name(), 1f, FusionFxTimeMap.map(function, 1f), 0f);
        }
    }

    @Test public void representativeCurvesMatchPennerDefinitions() {
        assertEquals(.25f, FusionFxTimeMap.map(FusionFxTimeMapFunction.EASE_IN_QUAD, .5f), 1e-6f);
        assertEquals(.75f, FusionFxTimeMap.map(FusionFxTimeMapFunction.EASE_OUT_QUAD, .5f), 1e-6f);
        assertEquals(.5f, FusionFxTimeMap.map(FusionFxTimeMapFunction.EASE_IN_OUT_CUBIC, .5f), 1e-6f);
        assertEquals(.5f, FusionFxTimeMap.map(FusionFxTimeMapFunction.EASE_OUT_IN_QUAD, .5f), 1e-6f);
        assertEquals(.5f, FusionFxTimeMap.map(FusionFxTimeMapFunction.EASE_OUT_IN_EXPO, .5f), 1e-6f);
    }

    @Test public void normalizedInputIsClamped() {
        assertEquals(0f, FusionFxTimeMap.map(FusionFxTimeMapFunction.LINEAR, -1f), 0f);
        assertEquals(1f, FusionFxTimeMap.map(FusionFxTimeMapFunction.LINEAR, 2f), 0f);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsUnknownNullCurve() {
        FusionFxTimeMap.map(null, .5f);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsNonFiniteInput() {
        FusionFxTimeMap.map(FusionFxTimeMapFunction.LINEAR, Float.NaN);
    }
}
