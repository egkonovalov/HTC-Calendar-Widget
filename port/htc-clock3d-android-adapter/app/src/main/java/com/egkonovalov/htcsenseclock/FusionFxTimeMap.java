package com.egkonovalov.htcsenseclock;

/**
 * Deterministic normalized easing curves for the recovered HTC time-map IDs.
 *
 * The native enum IDs are recovered, but the exact native implementations and
 * constants (especially Elastic) have not yet been compared against device output.
 * This class therefore provides a documented Penner-style compatibility model,
 * not a claim of bit-identical Fusion FX rendering.
 */
public final class FusionFxTimeMap {
    private FusionFxTimeMap() {}

    public static float map(FusionFxTimeMapFunction function, float t) {
        if (function == null) throw new IllegalArgumentException("function == null");
        if (!Float.isFinite(t)) throw new IllegalArgumentException("t must be finite");
        final double x = Math.max(0.0, Math.min(1.0, t));
        if (x == 0.0 || x == 1.0) return (float) x;
        final int id = function.nativeValue();
        final double y;
        switch (id) {
            case 0: y = x; break;
            case 1: y = x*x; break;
            case 2: y = 1-Math.pow(1-x,2); break;
            case 3: y = x<.5 ? 2*x*x : 1-Math.pow(-2*x+2,2)/2; break;
            case 4: y = x<.5 ? (1-Math.pow(1-2*x,2))/2 : (1+Math.pow(2*x-1,2))/2; break;
            case 5: y = x*x*x; break;
            case 6: y = 1-Math.pow(1-x,3); break;
            case 7: y = x<.5 ? 4*x*x*x : 1-Math.pow(-2*x+2,3)/2; break;
            case 8: y = x<.5 ? (1-Math.pow(1-2*x,3))/2 : (1+Math.pow(2*x-1,3))/2; break;
            case 9: y = Math.pow(x,4); break;
            case 10: y = 1-Math.pow(1-x,4); break;
            case 11: y = x<.5 ? 8*Math.pow(x,4) : 1-Math.pow(-2*x+2,4)/2; break;
            case 12: y = x<.5 ? (1-Math.pow(1-2*x,4))/2 : (1+Math.pow(2*x-1,4))/2; break;
            case 13: y = Math.pow(x,5); break;
            case 14: y = 1-Math.pow(1-x,5); break;
            case 15: y = x<.5 ? 16*Math.pow(x,5) : 1-Math.pow(-2*x+2,5)/2; break;
            case 16: y = x<.5 ? (1-Math.pow(1-2*x,5))/2 : (1+Math.pow(2*x-1,5))/2; break;
            case 17: y = 1-Math.cos(x*Math.PI/2); break;
            case 18: y = Math.sin(x*Math.PI/2); break;
            case 19: y = -(Math.cos(Math.PI*x)-1)/2; break;
            case 20: y = x<.5 ? Math.sin(Math.PI*x/2) : .5 + (1-Math.cos(Math.PI*(x-.5)))/2; break;
            case 21: y = Math.pow(2,10*x-10); break;
            case 22: y = 1-Math.pow(2,-10*x); break;
            case 23: y = x<.5 ? Math.pow(2,20*x-10)/2 : 1-Math.pow(2,-20*x+10)/2; break;
            case 24: y = x==.5 ? .5 : (x<.5 ? (1-Math.pow(2,-20*x))/2 : .5 + Math.pow(2,20*x-20)/2); break;
            case 25: y = 1-Math.sqrt(1-x*x); break;
            case 26: y = Math.sqrt(1-Math.pow(x-1,2)); break;
            case 27: y = x<.5 ? (1-Math.sqrt(1-Math.pow(2*x,2)))/2
                    : (Math.sqrt(1-Math.pow(-2*x+2,2))+1)/2; break;
            case 28: y = x<.5 ? (1-Math.sqrt(1-Math.pow(1-2*x,2)))/2
                    : (1+Math.sqrt(1-Math.pow(2*x-1,2)))/2; break;
            case 29: y = elasticIn(x); break;
            case 30: y = elasticOut(x); break;
            case 31: y = x<.5 ? elasticIn(2*x)/2 : elasticOut(2*x-1)/2+.5; break;
            case 32: y = x<.5 ? elasticOut(2*x)/2 : elasticIn(2*x-1)/2+.5; break;
            case 33: { double c=1.70158; y=x*x*((c+1)*x-c); break; }
            case 34: { double c=1.70158; y=1+ (x-1)*(x-1)*((c+1)*(x-1)+c); break; }
            case 35: { double c=1.70158*1.525; y=x<.5
                    ? Math.pow(2*x,2)*((c+1)*2*x-c)/2
                    : (Math.pow(2*x-2,2)*((c+1)*(2*x-2)+c)+2)/2; break; }
            case 36: { double c=1.70158; y=x<.5
                    ? (1+ (2*x-1)*(2*x-1)*((c+1)*(2*x-1)-c))/2
                    : (1+ (2*x-1)*(2*x-1)*((c+1)*(2*x-1)+c))/2; break; }
            case 37: y = 1-bounceOut(1-x); break;
            case 38: y = bounceOut(x); break;
            case 39: y = x<.5 ? (1-bounceOut(1-2*x))/2 : (1+bounceOut(2*x-1))/2; break;
            case 40: y = x<.5 ? bounceOut(2*x)/2 : .5 + (1-bounceOut(2-2*x))/2; break;
            default: throw new IllegalArgumentException("Unsupported time-map ID: " + id);
        }
        return (float) y;
    }

    private static double elasticIn(double x) {
        double c=2*Math.PI/3;
        return -Math.pow(2,10*x-10)*Math.sin((x*10-10.75)*c);
    }
    private static double elasticOut(double x) {
        double c=2*Math.PI/3;
        return Math.pow(2,-10*x)*Math.sin((x*10-.75)*c)+1;
    }
    private static double bounceOut(double x) {
        double n=7.5625, d=2.75;
        if (x<1/d) return n*x*x;
        if (x<2/d) { x-=1.5/d; return n*x*x+.75; }
        if (x<2.5/d) { x-=2.25/d; return n*x*x+.9375; }
        x-=2.625/d; return n*x*x+.984375;
    }
}
