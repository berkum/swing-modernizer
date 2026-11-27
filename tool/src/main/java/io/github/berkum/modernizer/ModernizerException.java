package io.github.berkum.modernizer;

/** A refusal of the tool that the user can act on: reported as a message, with an exit code. */
public class ModernizerException extends RuntimeException {

    private final int exitCode;

    public ModernizerException(int exitCode, String message) {
        super(message);
        this.exitCode = exitCode;
    }

    public ModernizerException(int exitCode, String message, Throwable cause) {
        super(message, cause);
        this.exitCode = exitCode;
    }

    public int exitCode() {
        return exitCode;
    }
}
