package io.github.berkum.modernizer.estimate;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.ModernizerException;
import io.github.berkum.modernizer.ai.Budget;
import io.github.berkum.modernizer.metrics.AiTotals;
import io.github.berkum.modernizer.metrics.MetricsJournal;
import io.github.berkum.modernizer.run.Json;
import io.github.berkum.modernizer.run.Step;
import io.github.berkum.modernizer.run.StepManifest;
import io.github.berkum.modernizer.run.Workspace;

import java.nio.file.Files;
import java.time.Instant;
import java.util.UUID;

/**
 * No AI step runs without an estimate the user has approved: this class writes the approval and
 * checks it before every AI step.
 */
public final class ApprovalGate {

    static final String MSG_NO_ESTIMATE = "No estimate for '%s': run 'modernize estimate' first";
    static final String MSG_OUTDATED_ESTIMATE =
        "The estimate of '%s' is based on an earlier analysis: run 'modernize estimate' again";
    static final String MSG_AI_DISABLED =
        "AI is disabled for '%s' (ai.enabled: false): the steps run deterministically, there is nothing to approve";
    static final String MSG_NOTHING_TO_APPROVE = "The estimate of '%s' has no estimable step yet";
    static final String MSG_NO_APPROVAL =
        "Step '%s' calls the model and no estimate has been approved: run 'modernize estimate', then 'modernize approve'";
    static final String MSG_OUTDATED_APPROVAL =
        "The approval of '%s' was given for an earlier analysis: run 'modernize estimate' and 'modernize approve' again";
    static final String MSG_NOT_COVERED =
        "Step '%s' is not covered by the approval: it was not estimable then; estimate and approve again";
    static final String MSG_BUDGET_SPENT =
        "The budget of approval %s is spent (%d of %d tokens, %.2f of %.2f USD): estimate and approve again";

    private ApprovalGate() {}

    /** Approves the current estimate, with its margin or with the limits given by the user. */
    public static Approval approve(Workspace workspace, Long maxTokens, Double maxUsd) {
        String name = workspace.config().name();
        if (!Files.isRegularFile(workspace.estimateFile())) {
            throw refusal(MSG_NO_ESTIMATE, name);
        }
        Estimate estimate = Json.read(workspace.estimateFile(), Estimate.class);
        if (!estimate.analyzeFingerprint().equals(currentAnalysis(workspace))) {
            throw refusal(MSG_OUTDATED_ESTIMATE, name);
        }
        if (!estimate.aiEnabled()) {
            throw new ModernizerException(ExitCode.USAGE, String.format(MSG_AI_DISABLED, name));
        }
        if (estimate.estimableSteps().isEmpty()) {
            throw refusal(MSG_NOTHING_TO_APPROVE, name);
        }
        double factor = 1 + workspace.config().ai().approvalMargin();
        Approval approval = new Approval(UUID.randomUUID().toString(), name, estimate.analyzeFingerprint(),
            estimate.estimableSteps().stream().map(StepEstimate::step).toList(),
            estimate.totalTokens(), estimate.totalCostUsd(),
            maxTokens != null ? maxTokens : (long) Math.ceil(estimate.totalTokens() * factor),
            maxUsd != null ? maxUsd : estimate.totalCostUsd() * factor,
            Instant.now().toString());
        Json.write(workspace.approvalFile(), approval);
        return approval;
    }

    /** The budget an AI step may spend, or a refusal that says what to do. */
    public static Budget require(Workspace workspace, Step step, MetricsJournal journal) {
        if (!Files.isRegularFile(workspace.approvalFile())) {
            throw refusal(MSG_NO_APPROVAL, step.id());
        }
        Approval approval = Json.read(workspace.approvalFile(), Approval.class);
        if (!approval.analyzeFingerprint().equals(currentAnalysis(workspace))) {
            throw refusal(MSG_OUTDATED_APPROVAL, workspace.config().name());
        }
        if (!approval.steps().contains(step.id())) {
            throw refusal(MSG_NOT_COVERED, step.id());
        }
        Budget budget = new Budget(approval.id(), approval.maxTokens(), approval.maxUsd(),
            journal.spentUnder(approval.id()));
        if (budget.isSpentWith(AiTotals.NONE)) {
            throw refusal(MSG_BUDGET_SPENT, approval.id(), budget.spent().totalTokens(), approval.maxTokens(),
                budget.spent().costUsd(), approval.maxUsd());
        }
        return budget;
    }

    private static String currentAnalysis(Workspace workspace) {
        return workspace.manifest(Step.ANALYZE)
            .filter(manifest -> manifest.status() == StepManifest.Status.SUCCEEDED)
            .map(StepManifest::inputFingerprint)
            .orElse("");
    }

    private static ModernizerException refusal(String format, Object... args) {
        return new ModernizerException(ExitCode.APPROVAL_REQUIRED, String.format(format, args));
    }
}
