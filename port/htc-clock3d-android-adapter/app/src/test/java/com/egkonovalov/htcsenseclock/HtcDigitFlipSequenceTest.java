package com.egkonovalov.htcsenseclock;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class HtcDigitFlipSequenceTest {
    @Test public void twoStepFlipVisitsPrecedingNumberThenDestination(){
        List<HtcDigitFlipSequence.Step> steps=new ArrayList<>();
        List<Integer> completed=new ArrayList<>();
        HtcDigitFlipSequence sequence=new HtcDigitFlipSequence(12,60,
                new HtcDigitFlipSequence.Listener(){
                    @Override public void onStep(HtcDigitFlipSequence.Step step){steps.add(step);}
                    @Override public void onComplete(int value){completed.add(value);}
                });
        assertTrue(sequence.setDestination(15,2));
        assertEquals(1,steps.size());
        assertEquals(12,steps.get(0).fromNumber);
        assertEquals(14,steps.get(0).toNumber);
        assertEquals(1f,steps.get(0).playbackSpeed,0f);
        assertEquals(1,steps.get(0).oldFirstSlot);
        assertEquals(0,steps.get(0).newFirstSlot);
        sequence.onPlaybackComplete();
        assertEquals(2,steps.size());
        assertEquals(14,steps.get(1).fromNumber);
        assertEquals(15,steps.get(1).toNumber);
        sequence.onPlaybackComplete();
        assertEquals(java.util.Collections.singletonList(15),completed);
        assertFalse(sequence.isRunning());
        assertEquals(15,sequence.currentNumber());
    }

    @Test public void singleStepUsesHalfSpeedAndNoIntermediateNumber(){
        List<HtcDigitFlipSequence.Step> steps=new ArrayList<>();
        HtcDigitFlipSequence sequence=new HtcDigitFlipSequence(8,60,
                new HtcDigitFlipSequence.Listener(){
                    @Override public void onStep(HtcDigitFlipSequence.Step step){steps.add(step);}
                    @Override public void onComplete(int value){}
                });
        sequence.setDestination(9,1);
        assertEquals(1,steps.size());
        assertEquals(9,steps.get(0).toNumber);
        assertEquals(.5f,steps.get(0).playbackSpeed,0f);
        sequence.onPlaybackComplete();
        assertFalse(sequence.isRunning());
    }

    @Test public void retargetDuringActiveFlipWaitsForPlaybackCompletion(){
        List<HtcDigitFlipSequence.Step> steps=new ArrayList<>();
        List<Integer> completed=new ArrayList<>();
        HtcDigitFlipSequence sequence=new HtcDigitFlipSequence(34,60,
                new HtcDigitFlipSequence.Listener(){
                    @Override public void onStep(HtcDigitFlipSequence.Step step){steps.add(step);}
                    @Override public void onComplete(int value){completed.add(value);}
                });
        sequence.setDestination(36,2);
        assertEquals(1,steps.size());
        assertEquals(35,steps.get(0).toNumber);

        // Midnight arrives while the original 34 -> 35 M10 animation is active.
        sequence.setDestination(0,2);
        assertEquals("do not replace the active flip",1,steps.size());
        assertTrue(sequence.isRunning());

        sequence.onPlaybackComplete();
        assertEquals(2,steps.size());
        assertEquals(35,steps.get(1).fromNumber);
        assertEquals(59,steps.get(1).toNumber);
        sequence.onPlaybackComplete();
        assertEquals(3,steps.size());
        assertEquals(59,steps.get(2).fromNumber);
        assertEquals(0,steps.get(2).toNumber);
        sequence.onPlaybackComplete();
        assertEquals(java.util.Collections.singletonList(0),completed);
        assertFalse(sequence.isRunning());
    }

    @Test public void completionCallbackObservesIdleAfterLatestQueuedTargetFinishes(){
        List<HtcDigitFlipSequence.Step> steps=new ArrayList<>();
        List<Integer> completed=new ArrayList<>();
        HtcDigitFlipSequence[] holder=new HtcDigitFlipSequence[1];
        holder[0]=new HtcDigitFlipSequence(10,60,new HtcDigitFlipSequence.Listener(){
            @Override public void onStep(HtcDigitFlipSequence.Step step){steps.add(step);}
            @Override public void onComplete(int value){
                assertFalse("completion callback must observe an idle sequence",holder[0].isRunning());
                completed.add(value);
            }
        });
        holder[0].setDestination(12,2);
        holder[0].setDestination(15,2); // queue the latest target during active playback
        assertTrue(holder[0].isRunning());
        assertTrue(completed.isEmpty());

        holder[0].onPlaybackComplete(); // finish 10 -> 11, start queued 11 -> 14
        assertEquals(2,steps.size());
        assertTrue(completed.isEmpty());
        holder[0].onPlaybackComplete(); // finish 11 -> 14, start queued 14 -> 15
        assertEquals(3,steps.size());
        assertTrue(completed.isEmpty());
        holder[0].onPlaybackComplete(); // finish final queued step
        assertEquals(java.util.Collections.singletonList(15),completed);
        assertFalse(holder[0].isRunning());
    }

    @Test public void sameDestinationDoesNotStartAnimation(){
        HtcDigitFlipSequence sequence=new HtcDigitFlipSequence(23,24,null);
        assertFalse(sequence.setDestination(23,2));
        assertFalse(sequence.isRunning());
    }

    @Test public void wrapAroundUsesModuloForIntermediateStep(){
        List<Integer> destinations=new ArrayList<>();
        HtcDigitFlipSequence sequence=new HtcDigitFlipSequence(0,60,
                new HtcDigitFlipSequence.Listener(){
                    @Override public void onStep(HtcDigitFlipSequence.Step step){destinations.add(step.toNumber);}
                    @Override public void onComplete(int value){}
                });
        sequence.setDestination(0,2);
        assertEquals(0,destinations.size()); // destination is already current
        sequence.setDestination(1,2);
        assertEquals(Integer.valueOf(0),destinations.get(0));
        sequence.onPlaybackComplete();
        assertEquals(Integer.valueOf(1),destinations.get(1));
    }
}
