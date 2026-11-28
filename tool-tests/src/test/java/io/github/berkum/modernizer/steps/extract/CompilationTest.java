package io.github.berkum.modernizer.steps.extract;

import io.github.berkum.modernizer.FixtureApp;
import io.github.berkum.modernizer.config.ConfigLoader;
import io.github.berkum.modernizer.config.ProjectConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class CompilationTest {

    @TempDir
    Path tmp;

    @Test
    void withoutRuntime_theToolsJdkCompiles_atTheSourceLevel() throws Exception {
        ProjectConfig config = ConfigLoader.load(FixtureApp.create(tmp).config());
        Path sources = Files.createDirectories(tmp.resolve("ok/a"));
        // Uses a deprecated API: javac adds notes, which are not errors
        Files.writeString(sources.resolve("A.java"), "package a;\npublic class A { int x() { return new java.util.Date(1, 1, 1).getYear(); } }\n");

        Compilation compilation = Compilation.compile(config, tmp.resolve("ok"), tmp.resolve("work-ok"));

        assertThat(compilation.succeeded()).as(String.join("\n", compilation.errors())).isTrue();
        assertThat(tmp.resolve("work-ok/classes/a/A.class")).exists();
        assertThat(compilation.errors()).noneMatch(line -> line.startsWith("Note:"));
    }

    @Test
    void withARuntime_itsJdkCompiles_atItsRelease() throws Exception {
        FixtureApp app = FixtureApp.create(tmp);
        String javaHome = Path.of(System.getProperty("java.home")).toString().replace('\\', '/');
        app.writeConfig(FixtureApp.defaultConfig() + "runtime:\n  javaHome: \"" + javaHome + "\"\n  classes: [build]\n  release: 17\n");
        Path sources = Files.createDirectories(tmp.resolve("rt/c"));
        Files.writeString(sources.resolve("C.java"), "package c;\npublic class C {}\n");

        Compilation compilation = Compilation.compile(ConfigLoader.load(app.config()), tmp.resolve("rt"), tmp.resolve("work-rt"));

        assertThat(compilation.succeeded()).as(String.join("\n", compilation.errors())).isTrue();
    }

    @Test
    void sourcesThatDoNotCompile_giveTheErrors() throws Exception {
        ProjectConfig config = ConfigLoader.load(FixtureApp.create(tmp).config());
        Path sources = Files.createDirectories(tmp.resolve("bad/b"));
        Files.writeString(sources.resolve("B.java"), "package b;\npublic class B { Missing m; }\n");

        Compilation compilation = Compilation.compile(config, tmp.resolve("bad"), tmp.resolve("work-bad"));

        assertThat(compilation.succeeded()).isFalse();
        assertThat(compilation.errors()).anySatisfy(line -> assertThat(line).contains("B.java").contains("error"));
    }
}
