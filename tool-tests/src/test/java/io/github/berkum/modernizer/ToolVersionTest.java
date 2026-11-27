package io.github.berkum.modernizer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class ToolVersionTest {

    @TempDir
    Path tmp;

    @Test
    void codeFingerprint_isTheSha256OfTheToolsCode_computedOnce() {
        assertThat(ToolVersion.codeFingerprint()).matches("[0-9a-f]{128}").isSameAs(ToolVersion.codeFingerprint());
        assertThat(ToolVersion.codeFingerprint()).isEqualTo(
            ToolVersion.fingerprintOf(ToolVersion.codeLocation(ToolVersion.class))
                + ToolVersion.fingerprintOf(ToolVersion.codeLocation(io.github.berkum.modernizer.runner.Runner.class)));
    }

    @Test
    void fingerprintOfADirectory_changesWithAnyClassFile_andOfAFile_withItsContent() throws Exception {
        Path classes = Files.createDirectories(tmp.resolve("classes/pkg"));
        Files.writeString(classes.resolve("A.class"), "one");
        String before = ToolVersion.fingerprintOf(tmp.resolve("classes"));
        Files.writeString(classes.resolve("A.class"), "two");
        Path jar = tmp.resolve("tool.jar");
        Files.writeString(jar, "jar");

        assertThat(ToolVersion.fingerprintOf(tmp.resolve("classes"))).isNotEqualTo(before);
        assertThat(ToolVersion.fingerprintOf(jar)).isNotEqualTo(ToolVersion.fingerprintOf(tmp.resolve("classes")));
    }

    @Test
    void version_isTheOneOfTheJar_orDevelopmentWhenRunFromClasses() {
        String version = ToolVersion.current();

        assertThat(version).isNotBlank();
        assertThat(new ToolVersion().getVersion()).containsExactly("modernize " + version);
    }
}
