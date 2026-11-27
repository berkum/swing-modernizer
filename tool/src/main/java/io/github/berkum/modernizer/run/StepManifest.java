package io.github.berkum.modernizer.run;

import java.util.List;

/**
 * What a step did, written next to its outputs. A step whose manifest records a success with the
 * same input fingerprint is up to date and is not run again.
 *
 * @param step             identifier of the step
 * @param toolVersion      version of the tool that ran it
 * @param inputFingerprint SHA-256 of everything the step read
 * @param status           outcome of the run
 * @param startedAt        ISO-8601 instant
 * @param finishedAt       ISO-8601 instant
 * @param outputs          files written, relative to the step directory
 */
public record StepManifest(
    String step,
    String toolVersion,
    String inputFingerprint,
    Status status,
    String startedAt,
    String finishedAt,
    List<String> outputs) {

    public static final String FILE_NAME = "manifest.json";

    public enum Status { SUCCEEDED, FAILED, NOT_IMPLEMENTED }

    public boolean succeededWith(String fingerprint) {
        return status == Status.SUCCEEDED && inputFingerprint.equals(fingerprint);
    }
}
