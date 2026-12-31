package com.egkonovalov.htcsenseclock;

/**
 * Connects recovered DigitControl state, M10 top/bottom tile timelines and
 * the original minute/hour root flip timeline into one playback loop.
 */
public final class HtcDigitFlipController implements
        HtcDigitFlipSequence.Listener, HtcM10TimelineExecutor.PlaybackListener {

    public interface Listener {
        void onComplete(int finalNumber);
    }

    private final HtcM10SceneAssetLoader.Scene scene;
    private final HtcM10TimelineExecutor executor;
    private final String rootTimeline;
    private final String playbackTimelineOffset;
    private final Listener listener;
    private final HtcDigitFlipSequence sequence;

    public HtcDigitFlipController(HtcM10SceneAssetLoader.Scene scene,
                                  HtcM10TimelineExecutor executor,
                                  String rootTimeline,
                                  int initialNumber, int maxNumber,
                                  Listener listener) {
        if (scene == null || executor == null || rootTimeline == null
                || !executor.hasControl(rootTimeline))
            throw new IllegalArgumentException("scene, executor and valid root timeline are required");
        this.scene = scene;
        this.executor = executor;
        this.rootTimeline = rootTimeline;
        this.playbackTimelineOffset=HtcDigitControlTopology.inspect(scene,rootTimeline)
                .playbackTimelineOffset();
        if(!executor.hasControl(playbackTimelineOffset))
            throw new IllegalArgumentException("original tile flip animation timeline is missing");
        this.listener = listener;
        this.sequence = new HtcDigitFlipSequence(initialNumber, maxNumber, this);
        executor.addPlaybackListener(this);
    }

    /** Starts the original one-step or two-step DigitControl transition. */
    public boolean setDestination(int target, int flipCount) {
        return sequence.setDestination(target, flipCount);
    }

    public boolean isRunning() { return sequence.isRunning(); }
    public int currentNumber() { return sequence.currentNumber(); }

    @Override public void onStep(HtcDigitFlipSequence.Step step) {
        HtcDigitControlBinding binding =
                HtcDigitControlBinding.bind(scene, step.slotState(), rootTimeline);
        binding.applyTo(executor);
        if (!HtcClockPlaybackScript.playDigitFlip(executor, playbackTimelineOffset,
                step.playbackSpeed)) {
            throw new IllegalStateException("could not start HTC tile flip animation: " + playbackTimelineOffset);
        }
    }

    @Override public void onPlaybackComplete(String timelineName, boolean triggerEvent) {
        if (triggerEvent && playbackTimelineOffset.equals(timelineName)) {
            sequence.onPlaybackComplete();
        }
    }

    @Override public void onComplete(int finalNumber) {
        if (listener != null) listener.onComplete(finalNumber);
    }
}
