package io.github.berkum.modernizer.steps.analyze;

import java.util.List;

/**
 * The Java sources of an application, counted. "Application" is the code of the application itself;
 * "excluded" is what the configuration sets aside (vendored libraries, tests).
 *
 * @param roots       one entry per source root, paths relative to the configuration file
 * @param application totals of the application's own code
 * @param excluded    totals of the excluded code
 * @param ui          own files that import {@code javax.swing} or {@code java.awt}
 * @param sql         own files that import {@code java.sql} or {@code javax.sql}
 * @param uiAndSql    own files that import both: SQL reached from the interface code
 */
public record SourceInventory(
    List<Root> roots,
    Size application,
    Size excluded,
    long ui,
    long sql,
    long uiAndSql) {

    public record Root(String path, Size application, Size excluded) {}

    public record Size(long files, long lines, long bytes) {

        public static final Size ZERO = new Size(0, 0, 0);

        public Size plus(Size other) {
            return new Size(files + other.files, lines + other.lines, bytes + other.bytes);
        }
    }
}
