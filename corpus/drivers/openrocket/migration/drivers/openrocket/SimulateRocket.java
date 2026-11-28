package migration.drivers.openrocket;

import info.openrocket.core.document.OpenRocketDocument;
import info.openrocket.core.document.Simulation;
import info.openrocket.core.file.GeneralRocketLoader;
import info.openrocket.core.logging.Warning;
import info.openrocket.core.logging.WarningSet;
import info.openrocket.core.models.wind.MultiLevelPinkNoiseWindModel;
import info.openrocket.core.models.wind.PinkNoiseWindModel;
import info.openrocket.core.simulation.FlightData;
import info.openrocket.core.simulation.FlightDataBranch;
import info.openrocket.core.simulation.FlightDataType;
import info.openrocket.core.simulation.FlightEvent;
import info.openrocket.core.simulation.SimulationOptions;
import info.openrocket.core.startup.OpenRocketCore;

import java.io.File;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Scenario driver of OpenRocket for the characterization: opens a rocket file (.ork) with the original
 * core, without its Swing interface, runs every simulation it contains and prints the flight results as
 * JSON. Written for OpenRocket, so it belongs with its configuration, not with the tool.
 * <p>OpenRocket draws a new random seed for each simulation (wind turbulence, stepper) and does not save
 * it in the file: the same file gives a slightly different flight at every run. The driver fixes both
 * seeds to {@link #SEED}, so that a run is reproducible; the file's own wind settings are kept.
 * <p>Usage: {@code SimulateRocket <rocket file> [<output.json>]}
 */
public final class SimulateRocket {

    /** Seed of every simulation: an arbitrary constant, the same for the original and the generated back-end. */
    static final int SEED = 20261128;

    private SimulateRocket() {}

    /** Opens the file, simulates and returns the JSON: the entry point of the generated back-end. */
    public static synchronized String run(String file) throws Exception {
        return toJson(simulate(Path.of(file).toAbsolutePath()));
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Usage: SimulateRocket <rocket file (.ork)> [<output.json>]");
            System.exit(2);
        }
        // The original code logs on stdout: keep stdout for the JSON only
        PrintStream out = System.out;
        System.setOut(System.err);

        String json = toJson(simulate(Path.of(args[0]).toAbsolutePath()));
        if (args.length > 1) {
            Files.writeString(Path.of(args[1]), json, StandardCharsets.UTF_8);
        } else {
            out.println(json);
        }
        // The database loaders of the core keep non-daemon threads
        System.exit(0);
    }

    static OpenRocketDocument simulate(Path file) throws Exception {
        OpenRocketCore.initialize();
        OpenRocketDocument document = new GeneralRocketLoader(file.toFile()).load();
        for (Simulation simulation : document.getSimulations()) {
            fixSeeds(simulation.getOptions());
            try {
                simulation.simulate();
            } catch (Exception e) {
                // Kept in the result: a simulation that fails is a behaviour to reproduce as well
            }
        }
        return document;
    }

    /** Fixes the random seeds that OpenRocket draws at random when the simulation options are created. */
    static void fixSeeds(SimulationOptions options) throws ReflectiveOperationException {
        options.setRandomSeed(SEED);
        reseed(options.getAverageWindModel());
        MultiLevelPinkNoiseWindModel levels = options.getMultiLevelWindModel();
        for (MultiLevelPinkNoiseWindModel.LevelWindModel level : levels.getLevels()) {
            reseed((PinkNoiseWindModel) field(MultiLevelPinkNoiseWindModel.LevelWindModel.class, "model").get(level));
        }
    }

    /** The wind model has no setter for its seed (a final field, XORed with a constant by its constructor). */
    private static void reseed(PinkNoiseWindModel model) throws ReflectiveOperationException {
        Field randomization = field(PinkNoiseWindModel.class, "SEED_RANDOMIZATION");
        field(PinkNoiseWindModel.class, "seed").setInt(model, SEED ^ randomization.getInt(null));
        field(PinkNoiseWindModel.class, "randomSource").set(model, null);
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    static String toJson(OpenRocketDocument document) {
        Json json = new Json();
        json.open('{');
        json.field("rocket", document.getRocket().getName());
        json.key("simulations").open('[');
        for (Simulation simulation : document.getSimulations()) {
            json.open('{');
            json.field("name", simulation.getName());
            json.field("status", simulation.getStatus().name());
            FlightData data = simulation.getSimulatedData();
            if (data != null) {
                flightData(json, data);
            }
            warnings(json, simulation.getSimulatedWarnings());
            json.close('}');
        }
        json.close(']');
        json.close('}');
        return json.toString();
    }

    private static void flightData(Json json, FlightData data) {
        json.field("maxAltitude", data.getMaxAltitude());
        json.field("maxVelocity", data.getMaxVelocity());
        json.field("maxAcceleration", data.getMaxAcceleration());
        json.field("maxMachNumber", data.getMaxMachNumber());
        json.field("timeToApogee", data.getTimeToApogee());
        json.field("flightTime", data.getFlightTime());
        json.field("groundHitVelocity", data.getGroundHitVelocity());
        json.field("launchRodVelocity", data.getLaunchRodVelocity());
        json.field("deploymentVelocity", data.getDeploymentVelocity());
        json.field("optimumDelay", data.getOptimumDelay());
        json.key("branches").open('[');
        for (FlightDataBranch branch : data.getBranches()) {
            json.open('{');
            json.field("name", branch.getName());
            json.field("points", branch.getLength());
            FlightEvent launchRod = branch.getFirstEvent(FlightEvent.Type.LAUNCHROD);
            if (launchRod != null) {
                int index = branch.getDataIndexOfTime(launchRod.getTime());
                json.field("stabilityAtLaunchRod", branch.getByIndex(FlightDataType.TYPE_STABILITY, index));
                json.field("cgAtLaunchRod", branch.getByIndex(FlightDataType.TYPE_CG_LOCATION, index));
                json.field("cpAtLaunchRod", branch.getByIndex(FlightDataType.TYPE_CP_LOCATION, index));
            }
            json.key("events").open('[');
            for (FlightEvent event : branch.getEvents()) {
                json.open('{');
                json.field("type", event.getType().name());
                json.field("time", event.getTime());
                json.close('}');
            }
            json.close(']');
            json.close('}');
        }
        json.close(']');
    }

    private static void warnings(Json json, WarningSet warnings) {
        List<String> texts = new ArrayList<>();
        if (warnings != null) {
            for (Warning warning : warnings) {
                texts.add(warning.getMessageDescription());
            }
        }
        texts.sort(null);
        json.key("warnings").open('[');
        for (String text : texts) {
            json.value(text);
        }
        json.close(']');
    }
}
