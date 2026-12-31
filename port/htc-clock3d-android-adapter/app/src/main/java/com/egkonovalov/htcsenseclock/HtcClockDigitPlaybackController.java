package com.egkonovalov.htcsenseclock;

/**
 * Binds wall-clock changes to the two original M10 DigitControl roots.
 *
 * The source clock is supplied by the host; no polling cadence or native
 * Fusion FX frame rate is invented here. A renderer receives each digit step
 * and the sampled M10 control frames, keyed by unique source offset.
 */
public final class HtcClockDigitPlaybackController {
    public interface Sink {
        void onDigitStep(String component, HtcDigitFlipSequence.Step step);
        default void onDigitFlipStart(String component,HtcDigitFlipSequence.Step step) {}
        default void onAmPmChanged(int amPm) {}
        void onTimelineFrame(String timeline, float frame,
                java.util.Map<String,HtcM10ControlFrame> controls,
                boolean completed, boolean triggerEvent);
        void onDigitComplete(String component, int value);
    }

    private final HtcDigitFlipRuntime minute;
    private final HtcDigitFlipRuntime hour;
    private final Sink sink;
    private final boolean twentyFourHour;
    private int lastHour, lastMinute;

    public HtcClockDigitPlaybackController(HtcM10SceneAssetLoader.Scene scene,
            HtcM10TimelineExecutor.Scheduler scheduler, Sink sink,
            int initialHour, int initialMinute, long frameDurationMs) {
        this(scene,scheduler,sink,initialHour,initialMinute,frameDurationMs,true);
    }

    public HtcClockDigitPlaybackController(HtcM10SceneAssetLoader.Scene scene,
            HtcM10TimelineExecutor.Scheduler scheduler, Sink sink,
            int initialHour, int initialMinute, long frameDurationMs, boolean twentyFourHour) {
        if (scene == null || scheduler == null || sink == null)
            throw new IllegalArgumentException("scene, scheduler and sink are required");
        if (initialHour < 0 || initialHour > 23 || initialMinute < 0 || initialMinute > 59)
            throw new IllegalArgumentException("initial time must be 24-hour time");
        this.sink=sink;
        // The Sense 3D clock port is intentionally fixed to 24-hour HH:mm,
        // regardless of the Android system's 12/24-hour preference.
        this.twentyFourHour=true;
        this.lastHour=initialHour;
        this.lastMinute=initialMinute;
        minute=new HtcDigitFlipRuntime(scene,scheduler,
                (name,frame,controls,done,event)->sink.onTimelineFrame(name,frame,controls,done,event),
                new HtcDigitFlipRuntime.DigitStateSink() {
                    @Override public void onDigitStep(HtcDigitFlipSequence.Step step) {
                        sink.onDigitStep("minute",step);
                    }
                    @Override public void onDigitFlipStart(HtcDigitFlipSequence.Step step) {
                        sink.onDigitFlipStart("minute",step);
                    }
                    @Override public void onDigitComplete(int value) {
                        sink.onDigitComplete("minute",value);
                    }
                },ClockWeatherControlNames.MINUTE_FLIP_TIMELINE,initialMinute,60,frameDurationMs);
        hour=new HtcDigitFlipRuntime(scene,scheduler,
                (name,frame,controls,done,event)->sink.onTimelineFrame(name,frame,controls,done,event),
                new HtcDigitFlipRuntime.DigitStateSink() {
                    @Override public void onDigitStep(HtcDigitFlipSequence.Step step) {
                        sink.onDigitStep("hour",step);
                    }
                    @Override public void onDigitFlipStart(HtcDigitFlipSequence.Step step) {
                        sink.onDigitFlipStart("hour",step);
                    }
                    @Override public void onDigitComplete(int value) {
                        sink.onDigitComplete("hour",value);
                    }
                },ClockWeatherControlNames.HOUR_FLIP_TIMELINE,
                displayHour(initialHour,twentyFourHour),24,frameDurationMs);
        sink.onAmPmChanged(this.twentyFourHour?-1:(initialHour>=12?1:0));
    }

    static int displayHour(int hour24,boolean twentyFourHour) {
        // Preserve the original widget's fixed 24-hour HH:mm presentation.
        return hour24;
    }

    /** Call when the host observes a new 24-hour wall-clock value. */
    public void onTimeChanged(int hour24, int minuteOfHour) {
        if (hour24 < 0 || hour24 > 23 || minuteOfHour < 0 || minuteOfHour > 59)
            throw new IllegalArgumentException("time must be in 24-hour range");
        if (minuteOfHour != lastMinute) {
            // Original HtcDigitalClock42View always calls setDestNumber(minutes, 2).
            // DigitControl therefore performs the intermediate previous-minute
            // step followed by the destination minute, even when only ones change.
            minute.setNumber(minuteOfHour,2);
            lastMinute=minuteOfHour;
        }
        if (hour24 != lastHour) {
            // Original HtcDigitalClock42View calls setDestNumber(hour) with its
            // default flipCount=1, including transitions such as 09 -> 10.
            int targetDisplayHour=displayHour(hour24,twentyFourHour);
            if(targetDisplayHour!=displayHour(lastHour,twentyFourHour))
                hour.setNumber(targetDisplayHour,1);
            sink.onAmPmChanged(twentyFourHour?-1:(hour24>=12?1:0));
            lastHour=hour24;
        }
    }

    public int lastHour() { return lastHour; }
    public int lastMinute() { return lastMinute; }
    public boolean isMinuteAnimating() { return minute.isRunning(); }
    public boolean isHourAnimating() { return hour.isRunning(); }
    public void stop() { minute.stop(); hour.stop(); }
}
