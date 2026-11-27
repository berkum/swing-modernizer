package io.github.berkum.modernizer;

import picocli.CommandLine.IVersionProvider;

/** The version of the tool, recorded in every manifest so that a new version re-runs the steps. */
public final class ToolVersion implements IVersionProvider {

    /** Used when the tool runs from classes rather than from its JAR (tests, IDE). */
    public static final String DEVELOPMENT = "development";

    public static String current() {
        String version = ToolVersion.class.getPackage().getImplementationVersion();
        return version == null ? DEVELOPMENT : version;
    }

    @Override
    public String[] getVersion() {
        return new String[] {"modernize " + current()};
    }
}
