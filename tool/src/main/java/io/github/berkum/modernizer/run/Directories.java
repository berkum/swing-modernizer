package io.github.berkum.modernizer.run;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

/** Directories that a step writes again from scratch: what an earlier run left there must not stay. */
public final class Directories {

    private Directories() {}

    /** Deletes the directory and everything in it, if it exists, then creates it empty. */
    public static Path recreate(Path directory) throws IOException {
        if (Files.exists(directory)) {
            try (Stream<Path> walk = Files.walk(directory)) {
                for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(path);
                }
            }
        }
        return Files.createDirectories(directory);
    }
}
