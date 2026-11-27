package io.github.berkum.modernizer.cli;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.estimate.Approval;
import io.github.berkum.modernizer.estimate.ApprovalGate;
import io.github.berkum.modernizer.metrics.AiTotals;
import io.github.berkum.modernizer.metrics.MetricEvent;
import io.github.berkum.modernizer.run.Workspace;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.Callable;

/** The user's go-ahead on the current estimate: the AI steps then run within its limits. */
@Command(name = "approve", description = "Approve the current estimate: the AI steps may then spend up to its limits")
public final class ApproveCommand extends CommonOptions implements Callable<Integer> {

    @Option(names = "--max-tokens", description = "Tokens allowed (default: the estimate plus the configured margin)")
    Long maxTokens;

    @Option(names = "--max-usd", description = "Cost allowed in USD (default: the estimate plus the configured margin)")
    Double maxUsd;

    @Override
    public Integer call() {
        Instant start = Instant.now();
        Workspace workspace = workspace();
        Approval approval = ApprovalGate.approve(workspace, maxTokens, maxUsd);
        spec.commandLine().getOut().println(String.format(
            "Approved %s for %s: up to %d tokens and %.2f USD (estimate: %d tokens, %.2f USD), steps %s",
            approval.id(), approval.application(), approval.maxTokens(), approval.maxUsd(),
            approval.estimatedTokens(), approval.estimatedUsd(), approval.steps()));
        runner(workspace).recordCommand("approve", MetricEvent.SUCCEEDED, start, Map.of(), AiTotals.NONE,
            approval.id());
        return ExitCode.SUCCESS;
    }
}
