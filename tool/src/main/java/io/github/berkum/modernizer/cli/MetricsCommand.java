package io.github.berkum.modernizer.cli;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.estimate.Estimate;
import io.github.berkum.modernizer.metrics.MetricsJournal;
import io.github.berkum.modernizer.metrics.MetricsReport;
import io.github.berkum.modernizer.run.Json;
import io.github.berkum.modernizer.run.Workspace;
import picocli.CommandLine.Command;

import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.Callable;

/** Step 7: aggregates the metrics journal into a report. Deterministic. */
@Command(name = "metrics", description = "7. Aggregate time, tokens and cost per step into metrics-report.json and .md")
public final class MetricsCommand extends CommonOptions implements Callable<Integer> {

    public static final String REPORT_JSON = "metrics-report.json";
    public static final String REPORT_MARKDOWN = "metrics-report.md";

    @Override
    public Integer call() throws IOException {
        Workspace workspace = workspace();
        Estimate estimate = Files.isRegularFile(workspace.estimateFile())
            ? Json.read(workspace.estimateFile(), Estimate.class)
            : null;
        MetricsReport report = MetricsReport.of(workspace.config().name(),
            new MetricsJournal(workspace.metricsFile()).events(), estimate);
        Json.write(workspace.root().resolve(REPORT_JSON), report);
        Files.writeString(workspace.root().resolve(REPORT_MARKDOWN), report.toMarkdown());
        spec.commandLine().getOut().print(report.toMarkdown());
        printConversion(workspace);
        return ExitCode.SUCCESS;
    }
}
