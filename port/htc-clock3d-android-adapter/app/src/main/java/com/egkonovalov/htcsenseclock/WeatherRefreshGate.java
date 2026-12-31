package com.egkonovalov.htcsenseclock;

/** Keeps weather redraws from replacing an in-flight original digit animation. */
final class WeatherRefreshGate {
    private WeatherRefreshGate() {}

    static boolean shouldDefer(boolean hourAnimating, boolean minuteAnimating) {
        return hourAnimating || minuteAnimating;
    }
}
