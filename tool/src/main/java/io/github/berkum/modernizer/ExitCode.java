package io.github.berkum.modernizer;

/** Exit codes of the CLI. */
public final class ExitCode {

    public static final int SUCCESS = 0;
    /** Unexpected failure. */
    public static final int FAILURE = 1;
    /** Invalid configuration or command-line usage. */
    public static final int USAGE = 2;
    /** The step exists in the pipeline but is not implemented yet. */
    public static final int NOT_IMPLEMENTED = 3;
    /** An AI step was refused: no approved estimate, an outdated one, or the budget is spent. */
    public static final int APPROVAL_REQUIRED = 4;
    /** A step needs the outputs of a previous step that has not succeeded. */
    public static final int MISSING_INPUT = 5;

    private ExitCode() {}
}
