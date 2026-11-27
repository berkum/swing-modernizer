package migration.drivers.projectlibre;

import com.projectlibre1.pm.task.Project;
import net.sf.mpxj.ProjectFile;
import net.sf.mpxj.reader.UniversalProjectReader;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exit criterion of phase 0: the original engine opens each sample project shipped with
 * ProjectLibre and recalculates its schedule without its interface, deterministically.
 */
class RecalculateScheduleTest {

    private static final Path SAMPLES = Path.of(System.getProperty("projectlibre.samples"));

    static Stream<Path> samples() throws IOException {
        try (Stream<Path> files = Files.list(SAMPLES)) {
            List<Path> mpp = files.filter(f -> f.toString().endsWith(".mpp")).sorted().toList();
            assertTrue(!mpp.isEmpty(), "no .mpp sample in " + SAMPLES);
            return mpp.stream();
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("samples")
    void sampleIsOpenedAndRecalculatedWithAllItsTasks(Path sample) throws Exception {
        Project project = RecalculateSchedule.open(sample);
        project.recalculate();

        // The same file read by MPXJ on its own (task 0 is MPXJ's project summary, not a task)
        ProjectFile reference = new UniversalProjectReader().read(sample.toFile());
        long declaredTasks = reference.getTasks().stream()
            .filter(task -> task.getID() != null && task.getID() != 0)
            .count();
        assertEquals(declaredTasks, RecalculateSchedule.tasks(project).size());

        Instant start = Instant.ofEpochMilli(project.getStart());
        Instant finish = Instant.ofEpochMilli(project.getEnd());
        assertTrue(start.isBefore(finish), () -> "start " + start + " is not before finish " + finish);
        assertTrue(RecalculateSchedule.tasks(project).stream().anyMatch(task -> task.isCritical()), "no critical task");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("samples")
    void recalculatingTwiceGivesTheSameResults(Path sample) throws Exception {
        Project first = RecalculateSchedule.open(sample);
        first.recalculate();
        Project second = RecalculateSchedule.open(sample);
        second.recalculate();

        assertEquals(RecalculateSchedule.toJson(first), RecalculateSchedule.toJson(second));
    }
}
