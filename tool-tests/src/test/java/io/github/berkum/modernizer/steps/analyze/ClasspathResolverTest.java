package io.github.berkum.modernizer.steps.analyze;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ClasspathResolverTest {

    @TempDir
    Path base;

    @Test
    void entries_arePathsOrGlobs_resolvedAgainstTheBaseDirectory_withoutDuplicates_inOrder() throws Exception {
        Path a = Files.createDirectories(base.resolve("lib")).resolve("a.jar");
        Path b = Files.createDirectories(base.resolve("lib/sub")).resolve("b.jar");
        Files.writeString(a, "");
        Files.writeString(b, "");
        Files.writeString(base.resolve("lib/readme.txt"), "");

        List<Path> classpath = ClasspathResolver.resolve(base, List.of("lib/**/*.jar", "lib/a.jar", "lib\\*.jar"));

        assertThat(classpath).containsExactly(a, b);
    }

    @Test
    void entriesThatMatchNothing_addNothing() {
        assertThat(ClasspathResolver.resolve(base, List.of("missing.jar", "missing/*.jar", "lib/**"))).isEmpty();
    }
}
