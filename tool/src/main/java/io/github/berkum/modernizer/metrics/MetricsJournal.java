package io.github.berkum.modernizer.metrics;

import io.github.berkum.modernizer.run.Json;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

/** The metrics of an application, one JSON object per line, appended and never rewritten. */
public final class MetricsJournal {

    private final Path file;

    public MetricsJournal(Path file) {
        this.file = file;
    }

    public synchronized void append(MetricEvent event) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, Json.line(event) + "\n", StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public List<MetricEvent> events() {
        if (!Files.isRegularFile(file)) {
            return List.of();
        }
        try {
            return Files.readAllLines(file, StandardCharsets.UTF_8).stream()
                .filter(line -> !line.isBlank())
                .map(line -> Json.MAPPER.readValue(line, MetricEvent.class))
                .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** What the AI calls made under an approval have consumed so far. */
    public AiTotals spentUnder(String approvalId) {
        return events().stream()
            .filter(event -> approvalId.equals(event.approval()))
            .map(MetricEvent::ai)
            .reduce(AiTotals.NONE, AiTotals::plus);
    }
}
