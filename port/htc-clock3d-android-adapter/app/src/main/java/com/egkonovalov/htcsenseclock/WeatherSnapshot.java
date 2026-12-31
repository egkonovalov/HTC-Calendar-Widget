package com.egkonovalov.htcsenseclock;

/** Immutable current and daily weather state derived from the shared Sense4 forecast cache. */
public final class WeatherSnapshot {
    public final String city, temperature, condition, high, low;
    public final int wmoCode, iconId;
    public final boolean night;
    public WeatherSnapshot(String city, String temperature, String condition,
            String high, String low, int wmoCode, int iconId, boolean night) {
        this.city=city; this.temperature=temperature; this.condition=condition;
        this.high=high; this.low=low; this.wmoCode=wmoCode; this.iconId=iconId; this.night=night;
    }
    public static WeatherSnapshot unavailable() {
        return new WeatherSnapshot("—","—°","Нет данных о погоде","—","—",-1,0,false);
    }
    public String dailyRange() { return "В " + high + "  Н " + low; }
}
