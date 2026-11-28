package migration.drivers.projectlibre;

import com.projectlibre1.company.DefaultUser;
import com.projectlibre1.exchange.MicrosoftImporter;
import com.projectlibre1.init.Init;
import com.projectlibre1.job.JobQueue;
import com.projectlibre1.session.SessionFactory;
import com.projectlibre1.util.Environment;
import com.projectlibre1.pm.task.NormalTask;
import com.projectlibre1.pm.task.Project;
import com.projectlibre1.pm.task.ProjectFactory;
import com.projectlibre1.pm.task.Task;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Scenario driver of ProjectLibre for the characterization: opens a project file with the original
 * engine, without its Swing interface, recalculates the schedule and prints the computed values as
 * JSON. Written for ProjectLibre, so it belongs with its configuration, not with the tool.
 * <p>Usage: {@code RecalculateSchedule <project file> [<output.json>]}
 */
public final class RecalculateSchedule {

    private RecalculateSchedule() {}

    /** Opens the file, recalculates and returns the JSON: the entry point of the generated back-end. */
    public static synchronized String run(String file) throws Exception {
        Project project = open(Path.of(file).toAbsolutePath());
        project.recalculate();
        return toJson(project);
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Usage: RecalculateSchedule <project file (.mpp, .xml)> [<output.json>]");
            System.exit(2);
        }
        Path input = Path.of(args[0]).toAbsolutePath();
        // The original code writes its progress traces on stdout: keep stdout for the JSON only
        PrintStream out = System.out;
        System.setOut(System.err);

        Project project = open(input);
        project.recalculate();

        String json = toJson(project);
        if (args.length > 1) {
            Files.writeString(Path.of(args[1]), json, StandardCharsets.UTF_8);
        } else {
            out.println(json);
        }
        System.exit(0);
    }

    /**
     * Starts the engine the way StartupFactory does for a standalone user (no server, no login),
     * without building the GraphicManager.
     */
    static void startStandaloneEngine() {
        Environment.setStandAlone(true);
        Environment.setUser(new DefaultUser());
        // Normally created by the GraphicManager; must exist before the first session is built
        SessionFactory.getInstance().setJobQueue(new JobQueue("Harness", false));
        Init.initialize();
    }

    /** Imports the file the way the original MicrosoftImporterTest does, but synchronously. */
    static Project open(Path file) throws Exception {
        startStandaloneEngine();
        MicrosoftImporter importer = new MicrosoftImporter();
        importer.setFileName(file.toString());
        importer.setProject(ProjectFactory.getInstance().createProject());
        importer.importFile();
        return importer.getProject();
    }

    static String toJson(Project project) {
        Json json = new Json();
        json.open('{');
        // Not written: the project name and the unique ids, which the engine generates from
        // counters global to the JVM ("Untitled N"): they are identities, not computed results
        json.field("start", instant(project.getStart()));
        json.field("finish", instant(project.getEnd()));
        json.key("tasks").open('[');
        for (Task task : tasks(project)) {
            json.open('{');
            json.field("id", task.getId());
            json.field("wbs", task.getWbs());
            json.field("name", task.getName());
            json.field("summary", task.isSummary());
            json.field("start", instant(task.getStart()));
            json.field("finish", instant(task.getEnd()));
            json.field("durationMillis", task.getDurationMillis());
            json.field("earlyStart", instant(task.getEarlyStart()));
            json.field("earlyFinish", instant(task.getEarlyFinish()));
            json.field("lateStart", instant(task.getLateStart()));
            json.field("lateFinish", instant(task.getLateFinish()));
            json.field("freeSlack", task.getFreeSlack());
            json.field("critical", task.isCritical());
            if (task instanceof NormalTask normal) {
                json.field("totalSlack", normal.getTotalSlackStart());
                json.field("cost", normal.getCost());
                json.field("work", normal.getWork());
            }
            json.close('}');
        }
        json.close(']');
        json.close('}');
        return json.toString();
    }

    static List<Task> tasks(Project project) {
        List<Task> tasks = new ArrayList<>();
        for (Iterator<?> i = project.getTaskOutlineIterator(); i.hasNext(); ) {
            if (i.next() instanceof Task task) {
                tasks.add(task);
            }
        }
        return tasks;
    }

    private static String instant(long millis) {
        return millis == 0 ? null : Instant.ofEpochMilli(millis).toString();
    }
}
