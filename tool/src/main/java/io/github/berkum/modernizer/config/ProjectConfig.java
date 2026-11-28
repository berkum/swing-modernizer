package io.github.berkum.modernizer.config;

import java.nio.file.Path;
import java.util.List;

/**
 * Everything the tool knows about one application of the corpus. The tool itself contains nothing
 * specific to an application: what differs between applications is declared here.
 *
 * @param name        identifies the application; its outputs go to {@code <runs>/<name>}
 * @param baseDir     directory of the configuration file, against which the paths are resolved
 * @param sourceRoots directories of Java sources that make up the application
 * @param resourceRoots directories of resources kept apart from the sources (their non-Java files
 *                    are resources too)
 * @param excludes    glob patterns, relative to a source root, of sources that are not the
 *                    application's own code (vendored libraries, tests)
 * @param vendored    glob patterns, relative to a source root, of libraries whose sources are copied
 *                    into the application's: not analysed, but extracted with the code that needs them
 * @param classpath   JAR files or directories the sources compile against (globs allowed)
 * @param license     licence of the application, carried into everything generated from it
 * @param analysis    how to read the sources
 * @param domains     the business domains, in the order the inventory presents them
 * @param runtime     how to run the original code (characterization); null when not configured
 * @param characterization what the characterization runs
 * @param generation  how the back-end and the front-end are generated
 * @param ai          the optional AI assistance: off unless the configuration turns it on
 */
public record ProjectConfig(
    String name,
    Path baseDir,
    List<Path> sourceRoots,
    List<Path> resourceRoots,
    List<String> excludes,
    List<String> vendored,
    List<String> classpath,
    License license,
    Analysis analysis,
    List<Domain> domains,
    Runtime runtime,
    Characterization characterization,
    Generation generation,
    Ai ai) {

    /**
     * @param spdx        SPDX identifier of the licence, e.g. {@code CPAL-1.0}
     * @param attribution notice that every generated artifact must carry
     * @param logo        image the generated interface shows (relative to the configuration file), if any
     * @param url         where the logo links to, if any
     */
    public record License(String spdx, String attribution, String logo, String url) {}

    /**
     * @param packageName        Java package of the generated code
     * @param dependencies       Maven coordinates added to the generated back-end (e.g. a newer
     *                           annotation processor than the application's)
     * @param excludeLibraries   globs on the file names of the application's libraries that the
     *                           back-end does not take (those replaced by {@code dependencies})
     */
    public record Generation(String packageName, List<String> dependencies, List<String> excludeLibraries) {}

    /**
     * @param sourceLevel Java language level of the sources (e.g. 11, 21)
     * @param encoding    character set of the sources
     * @param uiPackages  packages of interface toolkits used besides Swing, AWT and JavaFX
     *                    (e.g. {@code org.jdesktop.swingx}); a type in one of them is interface code
     * @param uiApplicationPackages globs on qualified names ({@code com.acme.ui.**}) of the
     *                    application's own types that are interface code even when they do not
     *                    extend an interface type (view models, display caches...)
     */
    public record Analysis(int sourceLevel, String encoding, List<String> uiPackages, List<String> uiApplicationPackages) {}

    /**
     * @param name     identifier of the domain (e.g. {@code scheduling})
     * @param packages globs on qualified type names ({@code com.acme.billing.**}); the first
     *                 domain that matches a type gets its rules
     * @param priority whether the domain is a priority of the migration
     */
    public record Domain(String name, List<String> packages, boolean priority) {}

    /**
     * The JVM that runs the original code, never the tool's own.
     *
     * @param javaHome  JDK to run it with (relative to the configuration file); null: the tool's JDK
     * @param classes   compiled code of the application (JAR files or directories, globs allowed)
     * @param libraries its libraries (globs allowed)
     * @param jvmArgs   options of that JVM (headless, time zone, locale...)
     * @param release   Java release the scenario drivers are compiled for
     */
    public record Runtime(String javaHome, List<String> classes, List<String> libraries, List<String> jvmArgs, int release) {}

    /**
     * @param maxCasesPerMethod generated cases per rule method, at most
     * @param timeoutMs         time a case may take before it is abandoned
     * @param scenarios         whole use cases run by a driver of the application
     */
    public record Characterization(int maxCasesPerMethod, long timeoutMs, List<Scenario> scenarios) {}

    /**
     * A use case of the application, run by a small driver program written for it: it belongs with
     * the configuration, not with the tool. The driver gets an input file as its argument and prints
     * the results as JSON on its standard output.
     *
     * @param name          identifier of the scenario
     * @param driverSources directory of the driver's Java sources, relative to the configuration file
     * @param mainClass     class with the driver's {@code main} method
     * @param inputs        input files, relative to the configuration file (globs allowed)
     */
    public record Scenario(String name, String driverSources, String mainClass, List<String> inputs) {}

    /**
     * The tool is deterministic: every step produces its complete outputs without a model. When
     * enabled, the model only improves what the steps can do with judgement (descriptions, names,
     * tangled cases), within an approved estimate.
     *
     * @param enabled                false by default: no call to any model is possible
     * @param model                  identifier of the model called when enabled
     * @param bytesPerToken          bytes of source code per input token, used until the
     *                               estimate is calibrated with the token-counting API
     * @param outputTokensPerInput   output tokens expected per input token
     * @param approvalMargin         the approved budget is the estimate times (1 + this margin)
     */
    public record Ai(boolean enabled, String model, double bytesPerToken, double outputTokensPerInput,
                     double approvalMargin) {}

    /** The configuration without absolute paths: the same on every machine, so fit for fingerprints. */
    public record Portable(String name, List<String> sourceRoots, List<String> resourceRoots, List<String> excludes,
                           List<String> vendored, List<String> classpath, License license, Analysis analysis, List<Domain> domains,
                           Runtime runtime, Characterization characterization, Generation generation, Ai ai) {}

    public Portable withoutBaseDir() {
        return new Portable(name, relative(sourceRoots), relative(resourceRoots), excludes, vendored, classpath, license, analysis,
            domains, runtime, characterization, generation, ai);
    }

    private List<String> relative(List<Path> paths) {
        return paths.stream().map(root -> baseDir.relativize(root).toString().replace('\\', '/')).toList();
    }
}
