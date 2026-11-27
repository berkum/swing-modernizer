package io.github.berkum.modernizer.estimate;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.ModernizerException;
import io.github.berkum.modernizer.ai.Pricing;
import io.github.berkum.modernizer.config.ProjectConfig;
import io.github.berkum.modernizer.run.Json;
import io.github.berkum.modernizer.run.Step;
import io.github.berkum.modernizer.run.StepManifest;
import io.github.berkum.modernizer.run.Workspace;
import io.github.berkum.modernizer.steps.analyze.AnalyzeStep;
import io.github.berkum.modernizer.steps.analyze.facts.AnalysisFacts;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Sizes the AI assistance from the analysis, without calling the model. With AI disabled (the
 * default), every step is deterministic and the estimate is zero.
 * <p>Sizing: with AI enabled, the mapping step asks the model about each method the analysis found
 * with business logic, once; its input is the source size of those methods divided by
 * {@code ai.bytesPerToken}, plus fixed instructions per call, and its output a ratio of the input. The later steps depend on the map
 * and are not estimable before it. Phase 1 replaces the ratio by the token-counting API on the
 * prompts actually planned, and the metrics compare every estimate with what was spent.
 */
public final class Estimator {

    /** Tokens of the instructions sent with each call, before the source itself. */
    public static final long INSTRUCTION_TOKENS_PER_CALL = 500;
    public static final String METHOD =
        "heuristic: bytes of the methods with logic / ai.bytesPerToken + " + INSTRUCTION_TOKENS_PER_CALL
            + " instruction tokens per call; output = input x ai.outputTokensPerInput (not calibrated yet)";

    public static final String METHOD_AI_DISABLED = "AI disabled (ai.enabled: false): every step runs deterministically";
    static final String BASIS_AI_DISABLED = "deterministic only: no call to a model";
    static final String MSG_ANALYZE_FIRST = "No successful analysis of '%s': run 'modernize analyze' first";
    static final String BASIS_MAP = "one call per method with business logic found by the analysis: %d methods, %d bytes";
    static final String BASIS_LATER = "depends on the outputs of '%s': estimable once it has run";

    private final Pricing pricing;

    public Estimator(Pricing pricing) {
        this.pricing = pricing;
    }

    public Estimate estimate(Workspace workspace) {
        ProjectConfig config = workspace.config();
        StepManifest analysis = workspace.manifest(Step.ANALYZE)
            .filter(manifest -> manifest.status() == StepManifest.Status.SUCCEEDED)
            .orElseThrow(() -> new ModernizerException(ExitCode.MISSING_INPUT,
                String.format(MSG_ANALYZE_FIRST, config.name())));
        AnalysisFacts.Summary facts = Json.read(
            workspace.stepDirectory(Step.ANALYZE).resolve(AnalyzeStep.FACTS_FILE), AnalysisFacts.class).summary();

        boolean enabled = config.ai().enabled();
        List<StepEstimate> steps = new ArrayList<>();
        for (Step step : Step.aiAssistableSteps()) {
            steps.add(!enabled ? deterministicOnly(step)
                : step == Step.MAP ? mapping(config, facts) : notYetEstimable(step));
        }
        return new Estimate(config.name(), enabled, analysis.inputFingerprint(), config.ai().model(),
            enabled ? METHOD : METHOD_AI_DISABLED, Instant.now().toString(), steps);
    }

    private static StepEstimate deterministicOnly(Step step) {
        return new StepEstimate(step.id(), true, BASIS_AI_DISABLED, 0, 0, 0, 0);
    }

    private StepEstimate mapping(ProjectConfig config, AnalysisFacts.Summary facts) {
        long calls = facts.withLogic();
        long inputTokens = (long) Math.ceil(facts.withLogicBytes() / config.ai().bytesPerToken())
            + calls * INSTRUCTION_TOKENS_PER_CALL;
        long outputTokens = (long) Math.ceil(inputTokens * config.ai().outputTokensPerInput());
        String basis = String.format(BASIS_MAP, facts.withLogic(), facts.withLogicBytes());
        return new StepEstimate(Step.MAP.id(), true, basis, calls, inputTokens, outputTokens,
            pricing.cost(config.ai().model(), inputTokens, outputTokens));
    }

    private static StepEstimate notYetEstimable(Step step) {
        String dependsOn = step.previous().orElseThrow().id();
        return new StepEstimate(step.id(), false, String.format(BASIS_LATER, dependsOn), 0, 0, 0, 0);
    }
}
