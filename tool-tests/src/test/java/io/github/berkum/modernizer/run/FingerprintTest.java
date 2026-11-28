package io.github.berkum.modernizer.run;

import io.github.berkum.modernizer.FixtureApp;
import io.github.berkum.modernizer.config.ConfigLoader;
import io.github.berkum.modernizer.config.ProjectConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FingerprintTest {

    @TempDir
    Path tmp;

    @Test
    void sameSourcesAndConfigurationInTwoPlaces_haveTheSameFingerprint() {
        ProjectConfig one = ConfigLoader.load(FixtureApp.create(tmp.resolve("one")).config());
        ProjectConfig two = ConfigLoader.load(FixtureApp.create(tmp.resolve("two")).config());

        assertThat(Fingerprint.of(Step.ANALYZE, one, new Workspace(one, tmp.resolve("runs-one"))))
            .isEqualTo(Fingerprint.of(Step.ANALYZE, two, new Workspace(two, tmp.resolve("runs-two"))))
            .matches("[0-9a-f]{64}");
    }

    @Test
    void editedSource_changesTheFingerprintOfTheAnalysis() {
        FixtureApp app = FixtureApp.create(tmp);
        ProjectConfig config = ConfigLoader.load(app.config());
        Workspace workspace = new Workspace(config, tmp.resolve("runs"));
        String before = Fingerprint.of(Step.ANALYZE, config, workspace);

        app.editSource(FixtureApp.FILES.getFirst(), "package app.ui;\npublic class Screen { int changed; }\n");

        assertThat(Fingerprint.of(Step.ANALYZE, config, workspace)).isNotEqualTo(before);
    }

    @Test
    void laterStep_dependsOnThePreviousManifest_notOnTheSources() {
        FixtureApp app = FixtureApp.create(tmp);
        ProjectConfig config = ConfigLoader.load(app.config());
        Workspace workspace = new Workspace(config, tmp.resolve("runs"));
        String withoutAnalysis = Fingerprint.of(Step.MAP, config, workspace);

        workspace.writeManifest(Step.ANALYZE, new StepManifest("analyze", "v", "abc",
            StepManifest.Status.SUCCEEDED, "t0", "t1", List.of()));
        String afterAnalysis = Fingerprint.of(Step.MAP, config, workspace);
        app.editSource(FixtureApp.FILES.getFirst(), "package app.ui;\nclass Edited {}\n");

        assertThat(afterAnalysis).isNotEqualTo(withoutAnalysis);
        assertThat(Fingerprint.of(Step.MAP, config, workspace)).isEqualTo(afterAnalysis);
    }

    @Test
    void characterization_dependsOnTheDriversAndTheClassesThatRun() throws Exception {
        FixtureApp app = FixtureApp.create(tmp);
        Files.createDirectories(app.dir().resolve("drivers/d"));
        Files.writeString(app.dir().resolve("drivers/d/D.java"), "package d; class D {}");
        Files.createDirectories(app.dir().resolve("classes"));
        Files.writeString(app.dir().resolve("classes/A.class"), "one");
        Files.writeString(app.dir().resolve("app.jar"), "jar");
        app.writeConfig(FixtureApp.defaultConfig() + "runtime:\n  classes: [classes, app.jar]\n"
            + "characterization:\n  scenarios:\n"
            + "    - {name: one, driverSources: drivers, mainClass: d.D, inputs: [x]}\n"
            + "    - {name: two, driverSources: missing, mainClass: d.D, inputs: [x]}\n");
        ProjectConfig config = ConfigLoader.load(app.config());
        Workspace workspace = new Workspace(config, tmp.resolve("runs"));
        String before = Fingerprint.of(Step.CHARACTERIZE, config, workspace);

        Files.writeString(app.dir().resolve("drivers/d/D.java"), "package d; class D { int changed; }");
        String driverChanged = Fingerprint.of(Step.CHARACTERIZE, config, workspace);
        Files.writeString(app.dir().resolve("app.jar"), "other jar");

        assertThat(driverChanged).isNotEqualTo(before);
        assertThat(Fingerprint.of(Step.CHARACTERIZE, config, workspace)).isNotEqualTo(driverChanged);
    }

    @Test
    void treeFingerprint_coversPathsAndContents() throws Exception {
        Path tree = Files.createDirectories(tmp.resolve("tree"));
        Files.writeString(tree.resolve("a.txt"), "same");
        String original = Fingerprint.ofTree(tree);

        Files.move(tree.resolve("a.txt"), tree.resolve("b.txt"));
        String renamed = Fingerprint.ofTree(tree);
        Files.writeString(tree.resolve("b.txt"), "other");

        assertThat(renamed).isNotEqualTo(original);
        assertThat(Fingerprint.ofTree(tree)).isNotEqualTo(renamed);
    }
}
