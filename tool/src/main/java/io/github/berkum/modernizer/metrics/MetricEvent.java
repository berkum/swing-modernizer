package io.github.berkum.modernizer.metrics;

import java.util.Map;

/**
 * One line of the metrics journal: one command run on one application.
 *
 * @param timestamp     ISO-8601 instant at the end of the run
 * @param invocation    identifier of the CLI invocation
 * @param application   name of the application
 * @param command       step or command ({@code analyze}, {@code estimate}...)
 * @param outcome       {@code succeeded}, {@code skipped} (up to date), {@code failed},
 *                      {@code not-implemented} or {@code refused}
 * @param toolVersion   version of the tool
 * @param durationMs    wall-clock duration
 * @param deterministic counts of the deterministic operations
 * @param ai            calls to the model and their cost
 * @param approval      identifier of the approval the AI calls were made under, if any
 */
public record MetricEvent(
    String timestamp,
    String invocation,
    String application,
    String command,
    String outcome,
    String toolVersion,
    long durationMs,
    Map<String, Long> deterministic,
    AiTotals ai,
    String approval) {

    public static final String SUCCEEDED = "succeeded";
    public static final String SKIPPED = "skipped";
    public static final String FAILED = "failed";
    public static final String NOT_IMPLEMENTED = "not-implemented";
    public static final String REFUSED = "refused";
}
