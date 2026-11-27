package io.github.berkum.modernizer.run;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.ModernizerException;

/** Thrown by a step that is part of the pipeline but not written yet. */
public final class NotImplementedException extends ModernizerException {

    static final String MSG = "Step '%s' is not implemented yet (planned for phase %d)";

    public NotImplementedException(Step step, int plannedPhase) {
        super(ExitCode.NOT_IMPLEMENTED, String.format(MSG, step.id(), plannedPhase));
    }
}
