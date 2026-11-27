package io.github.berkum.modernizer;

import picocli.CommandLine;
import picocli.CommandLine.IExecutionExceptionHandler;
import picocli.CommandLine.ParseResult;

/**
 * Turns the refusals of the tool into a message and an exit code instead of a stack trace.
 * Unexpected errors keep their stack trace.
 */
final class ErrorHandler implements IExecutionExceptionHandler {

    @Override
    public int handleExecutionException(Exception ex, CommandLine commandLine, ParseResult parseResult) {
        if (ex instanceof ModernizerException refusal) {
            commandLine.getErr().println(commandLine.getColorScheme().errorText(refusal.getMessage()));
            return refusal.exitCode();
        }
        commandLine.getErr().println(commandLine.getColorScheme().stackTraceText(ex));
        return ExitCode.FAILURE;
    }
}
