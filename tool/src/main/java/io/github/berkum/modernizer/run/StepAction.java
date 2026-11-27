package io.github.berkum.modernizer.run;

import java.util.List;

/** The work of one step. It reads and writes only through its {@link StepContext}. */
@FunctionalInterface
public interface StepAction {

    /** @return the files written, relative to the step's output directory */
    List<String> run(StepContext context) throws Exception;
}
