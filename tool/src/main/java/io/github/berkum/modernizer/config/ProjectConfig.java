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
 * @param excludes    glob patterns, relative to a source root, of sources that are not the
 *                    application's own code (vendored libraries, tests)
 * @param classpath   JAR files or directories the sources compile against (globs allowed)
 * @param license     licence of the application, carried into everything generated from it
 * @param ai          the optional AI assistance: off unless the configuration turns it on
 */
public record ProjectConfig(
    String name,
    Path baseDir,
    List<Path> sourceRoots,
    List<String> excludes,
    List<String> classpath,
    License license,
    Ai ai) {

    /**
     * @param spdx        SPDX identifier of the licence, e.g. {@code CPAL-1.0}
     * @param attribution notice that every generated artifact must carry
     */
    public record License(String spdx, String attribution) {}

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
    public record Portable(String name, List<String> sourceRoots, List<String> excludes, List<String> classpath,
                           License license, Ai ai) {}

    public Portable withoutBaseDir() {
        List<String> roots = sourceRoots.stream()
            .map(root -> baseDir.relativize(root).toString().replace('\\', '/'))
            .toList();
        return new Portable(name, roots, excludes, classpath, license, ai);
    }
}
