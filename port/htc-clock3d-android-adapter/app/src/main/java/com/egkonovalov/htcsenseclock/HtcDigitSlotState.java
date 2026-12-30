package com.egkonovalov.htcsenseclock;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Concrete four-slot digit assignment produced before each original HTC flip.
 * Slot order and old/new roles are taken from DigitControl.nextNumber().
 * Glyph selection is delegated to the recovered HtcDigitLayoutState; this
 * object intentionally does not infer top/bottom texture orientation.
 */
public final class HtcDigitSlotState {
    public static final class Slot {
        public final int index;
        public final boolean incoming;
        public final HtcDigitLayoutState digits;

        private Slot(int index, boolean incoming, HtcDigitLayoutState digits) {
            this.index = index;
            this.incoming = incoming;
            this.digits = digits;
        }
    }

    private final List<Slot> slots;

    private HtcDigitSlotState(HtcDigitFlipSequence.Step step) {
        slots = Collections.unmodifiableList(Arrays.asList(
                new Slot(0, true, step.newLayout),
                new Slot(1, false, step.oldLayout),
                new Slot(2, false, step.oldLayout),
                new Slot(3, true, step.newLayout)));
    }

    public static HtcDigitSlotState from(HtcDigitFlipSequence.Step step) {
        if (step == null) throw new IllegalArgumentException("digit step is required");
        return new HtcDigitSlotState(step);
    }

    public List<Slot> slots() { return slots; }
    public Slot slot(int index) {
        if (index < 0 || index >= slots.size()) throw new IndexOutOfBoundsException("slot " + index);
        return slots.get(index);
    }
}
