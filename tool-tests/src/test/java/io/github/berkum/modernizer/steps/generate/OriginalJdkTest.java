package io.github.berkum.modernizer.steps.generate;

import io.github.berkum.modernizer.FixtureApp;
import io.github.berkum.modernizer.config.ConfigLoader;
import io.github.berkum.modernizer.config.ProjectConfig;
import io.github.berkum.modernizer.run.Directories;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class OriginalJdkTest {

    @TempDir
    Path tmp;

    private ProjectConfig withJdk(FixtureApp app, String release) throws Exception {
        Path jdk = Files.createDirectories(app.dir().resolve("jdk"));
        if (release != null) {
            Files.writeString(jdk.resolve("release"), "IMPLEMENTOR=\"x\"\n" + release + "\n");
        }
        app.writeConfig(FixtureApp.defaultConfig() + "runtime:\n  javaHome: jdk\n  classes: [build]\n  jvmArgs: [\"-Da=1\"]\n");
        return ConfigLoader.load(app.config());
    }

    @Test
    void jdkBeforeJava15_getsNullPointerExceptionsWithoutDetail() throws Exception {
        FixtureApp app = FixtureApp.create(tmp);
        ProjectConfig config = withJdk(app, "JAVA_VERSION=\"11.0.33\"");

        OriginalJdk jdk = OriginalJdk.of(config);

        assertThat(jdk.version()).isEqualTo(11);
        assertThat(jdk.backEndJvmArgs(config))
            .containsExactly("-Da=1", "-XX:-OmitStackTraceInFastThrow", "-XX:-ShowCodeDetailsInExceptionMessages");
    }

    @Test
    void java8_isReadFromItsOldVersionNumber() throws Exception {
        FixtureApp app = FixtureApp.create(tmp);

        assertThat(OriginalJdk.of(withJdk(app, "JAVA_VERSION=\"1.8.0_402\"")).version()).isEqualTo(8);
    }

    @Test
    void recentJdk_needsOnlyTheDeterministicOptions_andAJdkWithoutReleaseFileIsTakenForTheCurrentOne() throws Exception {
        FixtureApp app = FixtureApp.create(tmp);
        ProjectConfig config = withJdk(app, "JAVA_VERSION=\"21.0.5\"");
        assertThat(OriginalJdk.of(config).backEndJvmArgs(config)).containsExactly("-Da=1", "-XX:-OmitStackTraceInFastThrow");

        ProjectConfig unknown = withJdk(FixtureApp.create(tmp.resolve("other")), null);
        assertThat(OriginalJdk.of(unknown).version()).isEqualTo(Runtime.version().feature());

        app.writeConfig(FixtureApp.defaultConfig() + "runtime:\n  classes: [build]\n");
        assertThat(OriginalJdk.of(ConfigLoader.load(app.config())).version()).isEqualTo(Runtime.version().feature());
    }

    @Test
    void optionsAreQuotedAsInAJavaArgumentFile() {
        assertThat(GenerateStep.quoted("-Dpath=C:\\a \"b\"")).isEqualTo("\"-Dpath=C:\\\\a \\\"b\\\"\"");
    }

    @Test
    void directoryWrittenAgain_isEmptiedFirst() throws Exception {
        Path dir = tmp.resolve("out");
        assertThat(Directories.recreate(dir)).isEmptyDirectory();
        Files.createDirectories(dir.resolve("a/b"));
        Files.writeString(dir.resolve("a/b/stale.txt"), "old");

        assertThat(Directories.recreate(dir)).isEmptyDirectory();
    }
}
