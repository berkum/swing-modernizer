package io.github.berkum.modernizer;

import javax.tools.ToolProvider;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The fixture application, compiled, with a runtime configuration and a scenario driver: what the
 * characterization and the later steps need to run it.
 */
public final class CompiledFixture {

    public static final String SCENARIO = "totals";
    public static final String DRIVER_CLASS = "driver.Totals";
    /** Prints the total of an order of each quantity written in the input file, as JSON. */
    static final String DRIVER = """
        package driver;

        import app.domain.Order;
        import java.nio.file.Files;
        import java.nio.file.Path;

        public final class Totals {
            public static String run(String path) throws Exception {
                String text = Files.readString(Path.of(path)).strip();
                Order order = new Order();
                return "{\\"input\\": \\"" + text + "\\", \\"total\\": " + order.total()
                    + ", \\"label\\": \\"" + order.label() + "\\"}";
            }

            public static void main(String[] args) throws Exception {
                System.out.print(run(args[0]));
            }
        }
        """;

    private CompiledFixture() {}

    /** Creates the fixture, compiles it and writes a configuration with its runtime and a scenario. */
    public static FixtureApp create(Path parent) {
        FixtureApp app = FixtureApp.create(parent);
        Path classes = app.dir().resolve("build/classes");
        try {
            Files.createDirectories(classes);
            List<String> arguments = new ArrayList<>(List.of("-d", classes.toString(), "--release", "21", "-proc:none", "-nowarn"));
            for (FixtureApp.SourceFile file : FixtureApp.applicationFiles()) {
                arguments.add(app.source(file).toString());
            }
            int status = ToolProvider.getSystemJavaCompiler().run(null, null, null, arguments.toArray(String[]::new));
            if (status != 0) {
                throw new IllegalStateException("The fixture application does not compile");
            }
            Path driver = app.dir().resolve("drivers/driver/Totals.java");
            Files.createDirectories(driver.getParent());
            Files.writeString(driver, DRIVER);
            Files.createDirectories(app.dir().resolve("inputs"));
            Files.writeString(app.dir().resolve("inputs/first.txt"), "first");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        app.writeConfig(runtimeConfig(FixtureApp.defaultConfig()));
        return app;
    }

    public static String runtimeConfig(String base) {
        return base + """
            runtime:
              classes: ["build/classes"]
              jvmArgs: ["-Djava.awt.headless=true", "-Duser.timezone=UTC"]
            characterization:
              maxCasesPerMethod: 5
              timeoutMs: 3000
              scenarios:
                - name: %s
                  driverSources: drivers
                  mainClass: %s
                  inputs: ["inputs/*.txt"]
            """.formatted(SCENARIO, DRIVER_CLASS);
    }
}
