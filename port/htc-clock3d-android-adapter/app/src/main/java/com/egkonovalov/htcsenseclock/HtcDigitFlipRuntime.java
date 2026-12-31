package com.egkonovalov.htcsenseclock;

/**
 * Connects the recovered HTC DigitControl state machine to the decoded M10
 * timeline executor. A visual renderer receives the exact old/new layer state
 * for each step and the sampled M10 frame stream.
 */
public final class HtcDigitFlipRuntime {
    public interface DigitStateSink {
        /** Apply old slots (1,2) before the original tile timeline resets to frame zero. */
        void onDigitStep(HtcDigitFlipSequence.Step step);
        /** Apply incoming slots (0,3) after reset and immediately before the 0..10 flip. */
        default void onDigitFlipStart(HtcDigitFlipSequence.Step step) {}
        void onDigitComplete(int finalNumber);
    }

    private final String timelineName;
    private final String playbackTimelineOffset;
    private final HtcM10TimelineExecutor executor;
    private final HtcDigitFlipSequence sequence;

    public HtcDigitFlipRuntime(HtcM10SceneAssetLoader.Scene scene,
            HtcM10TimelineExecutor.Scheduler scheduler,
            HtcM10TimelineExecutor.FrameSink frameSink,
            DigitStateSink digitSink, String timelineName,
            int initialNumber, int maxNumber, long frameDurationMs) {
        if (timelineName == null || timelineName.isEmpty())
            throw new IllegalArgumentException("timelineName is required");
        if (scene == null || scene.timeline(timelineName) == null)
            throw new IllegalArgumentException("digit root timeline not found: " + timelineName);
        if (digitSink == null) throw new IllegalArgumentException("digitSink is required");
        this.timelineName=timelineName;
        this.playbackTimelineOffset=HtcDigitControlTopology.playbackTimelineOffset(scene,timelineName);
        if(scene.controlAtOffset(playbackTimelineOffset)==null)
            throw new IllegalArgumentException("original tile flip animation timeline is missing");
        this.executor=new HtcM10TimelineExecutor(scene,scheduler,frameSink,null,frameDurationMs);
        this.sequence=new HtcDigitFlipSequence(initialNumber,maxNumber,new HtcDigitFlipSequence.Listener(){
            @Override public void onStep(HtcDigitFlipSequence.Step step) {
                digitSink.onDigitStep(step);
                // Original DigitControl: old slots first, reset mRoot, then incoming slots.
                executor.playFrames(HtcDigitFlipRuntime.this.playbackTimelineOffset,0,0,
                        FusionFxPlaybackMode.STOP_AT_END,step.playbackSpeed,false,0,
                        FusionFxTimeMapFunction.LINEAR);
                digitSink.onDigitFlipStart(step);
                executor.playFrames(HtcDigitFlipRuntime.this.playbackTimelineOffset,0,10,
                        FusionFxPlaybackMode.STOP_AT_END,step.playbackSpeed,true,0,
                        FusionFxTimeMapFunction.LINEAR);
            }
            @Override public void onComplete(int value) { digitSink.onDigitComplete(value); }
        });
        executor.addPlaybackListener((name,event)->{
            if (event && HtcDigitFlipRuntime.this.playbackTimelineOffset.equals(name))
                sequence.onPlaybackComplete();
        });
        // Original DigitControl.setCurrentNumber leaves its nested mRoot at frame 10.
        executor.setFrameAtOffset(playbackTimelineOffset,0f);
        executor.setFrameAtOffset(playbackTimelineOffset,10f);
    }

    public boolean setNumber(int number,int flipCount) {
        return sequence.setDestination(number,flipCount);
    }
    public void stop() {
        executor.stop(playbackTimelineOffset);
    }
    public boolean isRunning() { return sequence.isRunning(); }
    public int currentNumber() { return sequence.currentNumber(); }
    public HtcM10TimelineExecutor executor() { return executor; }
}
