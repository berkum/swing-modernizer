package io.github.berkum.modernizer.cli;

import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.run.NotImplementedException;
import io.github.berkum.modernizer.run.Step;
import io.github.berkum.modernizer.run.StepAction;
import io.github.berkum.modernizer.run.Workspace;
import io.github.berkum.modernizer.steps.analyze.AnalyzeStep;
import io.github.berkum.modernizer.steps.map.MapStep;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.util.concurrent.Callable;

/** One step of the pipeline as a subcommand. Running it twice on unchanged inputs does nothing. */
public abstract class StepCommand extends CommonOptions implements Callable<Integer> {

    @Option(names = "--force", description = "Run the step even if its inputs have not changed")
    boolean force;

    private final Step step;

    StepCommand(Step step) {
        this.step = step;
    }

    abstract StepAction action();

    @Override
    public Integer call() {
        Workspace workspace = workspace();
        runner(workspace).run(step, action(), force);
        return ExitCode.SUCCESS;
    }

    /** A step planned for a later phase. */
    static StepAction planned(Step step, int phase) {
        return context -> {
            throw new NotImplementedException(step, phase);
        };
    }

    @Command(name = "analyze", description = "1. Parse the sources: Swing components, listeners, models, SQL and file access")
    public static final class Analyze extends StepCommand {
        public Analyze() {
            super(Step.ANALYZE);
        }

        @Override
        StepAction action() {
            return new AnalyzeStep();
        }
    }

    @Command(name = "map", description = "2. Classify the code (UI / domain / mixed) and write the inventory of business rules")
    public static final class Map extends StepCommand {
        public Map() {
            super(Step.MAP);
        }

        @Override
        StepAction action() {
            return new MapStep();
        }
    }

    @Command(name = "characterize", description = "3. Generate a harness that runs the original logic without its UI and records reference outputs")
    public static final class Characterize extends StepCommand {
        public Characterize() {
            super(Step.CHARACTERIZE);
        }

        @Override
        StepAction action() {
            return new io.github.berkum.modernizer.steps.characterize.CharacterizeStep();
        }
    }

    @Command(name = "extract", description = "4. Move the business logic into domain classes without UI dependencies")
    public static final class Extract extends StepCommand {
        public Extract() {
            super(Step.EXTRACT);
        }

        @Override
        StepAction action() {
            return planned(Step.EXTRACT, 3);
        }
    }

    @Command(name = "generate", description = "5. Generate the Spring Boot back-end (REST API, persistence) and a React front-end")
    public static final class Generate extends StepCommand {
        public Generate() {
            super(Step.GENERATE);
        }

        @Override
        StepAction action() {
            return planned(Step.GENERATE, 3);
        }
    }

    @Command(name = "verify", description = "6. Replay the characterization tests against the new back-end and write the equivalence report")
    public static final class Verify extends StepCommand {
        public Verify() {
            super(Step.VERIFY);
        }

        @Override
        StepAction action() {
            return planned(Step.VERIFY, 4);
        }
    }
}
