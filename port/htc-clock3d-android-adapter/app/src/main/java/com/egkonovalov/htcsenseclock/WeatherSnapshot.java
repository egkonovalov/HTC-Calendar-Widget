package com.egkonovalov.htcsenseclock;

/** Provider-neutral weather state; intentionally empty until the original HTC provider is ported. */
public final class WeatherSnapshot {
    public final String city, temperature, condition;
    public WeatherSnapshot(String city, String temperature, String condition) {
        this.city = city; this.temperature = temperature; this.condition = condition;
    }
    public static WeatherSnapshot unavailable() {
        return new WeatherSnapshot("—", "—°", "Погодный источник ещё не перенесён");
    }
}
