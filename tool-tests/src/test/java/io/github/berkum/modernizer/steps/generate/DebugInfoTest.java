package io.github.berkum.modernizer.steps.generate;

import io.github.berkum.modernizer.CompiledFixture;
import io.github.berkum.modernizer.FixtureApp;
import io.github.berkum.modernizer.config.ConfigLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.assertj.core.api.Assertions.assertThat;

class DebugInfoTest {

    @TempDir
    Path tmp;

    @Test
    void classesCompiledByDefault_giveTheBackEndTheSameOptions() {
        FixtureApp app = CompiledFixture.create(tmp);

        DebugInfo info = DebugInfo.of(ConfigLoader.load(app.config()));

        assertThat(info).isEqualTo(DebugInfo.JAVAC_DEFAULT);
        assertThat(info.compilerArgs()).containsExactly("-g:source,lines");
    }

    @Test
    void classesWithVariableNames_inAJar_areCompiledWithThem() throws Exception {
        FixtureApp app = FixtureApp.create(tmp);
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(app.dir().resolve("app.jar")))) {
            jar.putNextEntry(new JarEntry("README.txt"));
            jar.write("LocalVariableTable".getBytes(StandardCharsets.UTF_8));
            jar.putNextEntry(new JarEntry("a/A.class"));
            jar.write("..LocalVariableTable..".getBytes(StandardCharsets.UTF_8));
        }
        app.writeConfig(FixtureApp.defaultConfig() + "runtime:\n  classes: [\"app.jar\", \"missing\"]\n");

        DebugInfo info = DebugInfo.of(ConfigLoader.load(app.config()));

        assertThat(info).isEqualTo(new DebugInfo(true));
        assertThat(info.compilerArgs()).containsExactly("-g");
    }

    @Test
    void withoutRuntime_javacDefaultIsAssumed() {
        FixtureApp app = FixtureApp.create(tmp);

        assertThat(DebugInfo.of(ConfigLoader.load(app.config()))).isEqualTo(DebugInfo.JAVAC_DEFAULT);
        assertThat(DebugInfo.contains("ab".getBytes(), "abc".getBytes())).isFalse();
    }
}
