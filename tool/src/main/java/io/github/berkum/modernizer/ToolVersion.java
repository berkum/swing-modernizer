package io.github.berkum.modernizer;

import io.github.berkum.modernizer.runner.Runner;
import picocli.CommandLine.IVersionProvider;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;

/**
 * The version of the tool, recorded in every manifest, and the fingerprint of its code: a step
 * runs again when the tool that produced its outputs has changed, even under the same version.
 */
public final class ToolVersion implements IVersionProvider {

    /** Used when the tool runs from classes rather than from its JAR (tests, IDE). */
    public static final String DEVELOPMENT = "development";

    private static String codeFingerprint;

    public static String current() {
        String version = ToolVersion.class.getPackage().getImplementationVersion();
        return version == null ? DEVELOPMENT : version;
    }

    /**
     * SHA-256 of the tool's code: its own JAR and the runner's (the runner shapes the reference
     * outputs), or their class files when they run from directories.
     */
    public static synchronized String codeFingerprint() {
        if (codeFingerprint == null) {
            codeFingerprint = fingerprintOf(codeLocation(ToolVersion.class)) + fingerprintOf(codeLocation(Runner.class));
        }
        return codeFingerprint;
    }

    static Path codeLocation(Class<?> type) {
        try {
            return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    static String fingerprintOf(Path location) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            List<Path> files;
            if (Files.isDirectory(location)) {
                try (Stream<Path> walk = Files.walk(location)) {
                    files = walk.filter(Files::isRegularFile).sorted().toList();
                }
            } else {
                files = List.of(location);
            }
            for (Path file : files) {
                digest.update(location.relativize(file).toString().replace('\\', '/').getBytes());
                digest.update(Files.readAllBytes(file));
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by every Java platform", e);
        }
    }

    @Override
    public String[] getVersion() {
        return new String[] {"modernize " + current()};
    }
}
