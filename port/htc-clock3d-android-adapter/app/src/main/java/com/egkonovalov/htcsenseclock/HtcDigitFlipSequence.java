package com.egkonovalov.htcsenseclock;

/**
 * State machine copied from the original HTC DigitControl.setDestNumber(),
 * nextNumber() and PlaybackCompleteListener. A renderer consumes each Step
 * to populate the four flip layers before the root timeline is played.
 */
public final class HtcDigitFlipSequence {
    public interface Listener {
        void onStep(Step step);
        void onComplete(int finalNumber);
    }

    public static final class Step {
        public final int fromNumber, toNumber, remainingAfterThisStep;
        public final float playbackSpeed;
        public final HtcDigitLayoutState oldLayout, newLayout;
        /** Original DigitControl slot indices: old=(1,2), new=(0,3). */
        public final int oldFirstSlot=1, oldSecondSlot=2, newFirstSlot=0, newSecondSlot=3;
        Step(int from,int to,int remaining,float speed,int max) {
            fromNumber=from; toNumber=to; remainingAfterThisStep=remaining;
            playbackSpeed=speed;
            oldLayout=HtcDigitLayoutState.forNumber(from,max);
            newLayout=HtcDigitLayoutState.forNumber(to,max);
        }

        /** Four original flip slots, ready for the M10 layer binder. */
        public HtcDigitSlotState slotState() { return HtcDigitSlotState.from(this); }
    }

    private final int maxNumber;
    private final Listener listener;
    private int currentNumber, destinationNumber, nextNumber, flipCount;
    private float playbackSpeed;
    private boolean running;

    public HtcDigitFlipSequence(int initialNumber,int maxNumber,Listener listener) {
        if(maxNumber<=0) throw new IllegalArgumentException("maxNumber must be positive");
        this.maxNumber=maxNumber;
        this.currentNumber=Math.floorMod(initialNumber,maxNumber);
        this.destinationNumber=this.currentNumber;
        this.nextNumber=this.currentNumber;
        this.listener=listener;
    }

    /** Returns false when target is already displayed, matching original HTC behavior. */
    public boolean setDestination(int target,int requestedFlipCount) {
        int normalized=Math.floorMod(target,maxNumber);
        if(destinationNumber==normalized) return false;
        destinationNumber=normalized;
        flipCount=Math.max(0,requestedFlipCount);
        nextNumber=flipCount==2 ? Math.floorMod(normalized-1,maxNumber) : normalized;
        playbackSpeed=flipCount==2 ? 1.0f : 0.5f;
        running=true;
        playNext();
        return true;
    }

    /** Called only by the root timeline's playback-complete event. */
    public void onPlaybackComplete() {
        if(!running) return;
        nextNumber=Math.floorMod(nextNumber+1,maxNumber);
        playNext();
    }

    private void playNext() {
        if(flipCount==0) {
            running=false;
            currentNumber=destinationNumber;
            if(listener!=null) listener.onComplete(currentNumber);
            return;
        }
        flipCount--;
        Step step=new Step(currentNumber,nextNumber,flipCount,playbackSpeed,maxNumber);
        currentNumber=nextNumber;
        if(listener!=null) listener.onStep(step);
    }

    public boolean isRunning(){return running;}
    public int currentNumber(){return currentNumber;}
    public int destinationNumber(){return destinationNumber;}
    public int remainingFlipCount(){return flipCount;}
}
