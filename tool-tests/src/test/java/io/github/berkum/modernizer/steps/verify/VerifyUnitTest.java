package io.github.berkum.modernizer.steps.verify;

import io.github.berkum.modernizer.steps.characterize.CharacterizeStep;
import io.github.berkum.modernizer.steps.extract.ExtractionReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class VerifyUnitTest {

    @Test
    void scriptOfThePage_isTheFirstSourceThatIsAScript() {
        String page = "<link href=\"/a.css\"><script src=\"/assets/index-1.js\"></script>";

        assertThat(VerifyStep.between(page, "href=\"", "\"", ".css")).isEqualTo("/a.css");
        assertThat(VerifyStep.between(page, "src=\"", "\"", ".js")).isEqualTo("/assets/index-1.js");
        assertThat(VerifyStep.between(page, "src=\"", "\"", ".png")).isNull();
        assertThat(VerifyStep.between("src=\"open", "src=\"", "\"", ".js")).isNull();
    }

    @Test
    void textContainsAllWords_orNot() {
        assertThat(VerifyStep.containsAll("rules and scenarios", "rules", "scenarios")).isTrue();
        assertThat(VerifyStep.containsAll("rules", "rules", "scenarios")).isFalse();
        assertThat(VerifyStep.containsAll("", "x")).isFalse();
        assertThat(VerifyStep.command(List.of("a", "b"), "c")).containsExactly("a", "b", "c");
    }

    @Test
    void json_isComparedOnceWrittenTheSameWay() {
        assertThat(VerifyStep.normalize(" { \"a\" : 1.0 , \"b\" : [ true ] }\n")).isEqualTo("{\"a\":1.0,\"b\":[true]}");
        assertThat(VerifyStep.firstDifference("{\"a\":1}", "{\"a\":2}")).startsWith("à la position 5");
        assertThat(VerifyStep.firstDifference("{\"a\":1}", "{\"a\":1")).startsWith("à la position 6");
        assertThat(VerifyStep.firstDifference("{", "{\"b\":1}")).startsWith("à la position 1");
    }

    @Test
    void reportOfAFailedVerification_saysWhatFailed() {
        VerificationReport report = new VerificationReport("app",
            List.of(new VerificationReport.Check("back-end : gradlew bootJar", false, "BUILD FAILED")), false, 3, 1,
            List.of(new VerificationReport.Difference("r-0001#1", "{\"a\":1}", "HTTP 500")),
            List.of(new VerificationReport.ScenarioCheck("s", "in.txt", false, "à la position 0")),
            List.of(new VerificationReport.Check("la page du front-end est servie", false, null)),
            new ConversionScore(4, 1, 1, 1, 0, 1));

        assertThat(report.equivalent()).isFalse();
        assertThat(report.toMarkdown()).contains("Équivalence non atteinte").contains("2 cas de référence sur 3")
            .contains("**échec**").contains("BUILD FAILED").contains("| r-0001#1 |").contains("**non** — à la position 0")
            .contains("**25,0 % des règles d'affaires converties automatiquement").contains("| à démêler de l'interface | 1 | 25,0 % |")
            .contains(ConversionScore.SERVICES_URL);
        assertThat(VerificationReport.shorten("x".repeat(400))).hasSize(VerificationReport.MAX_TEXT + 1);
        assertThat(VerificationReport.percent(0, 0)).isEqualTo("—");
    }

    @Test
    void cases_areReplayedInTheirOrder_onAServerRestartedWhereTheOriginalsJvmEnded(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve(CharacterizeStep.CASES_FILE), String.join("\n",
            "{\"id\":\"r#1\",\"args\":[1]}", "{\"id\":\"r#2\",\"args\":[2]}", "",
            "{\"id\":\"r#3\",\"args\":[3]}", "{\"id\":\"r#4\",\"args\":[4]}"));
        Files.writeString(dir.resolve(CharacterizeStep.GOLDEN_FILE), "{\"id\":\"r#1\",\"outcome\":\"returned\"}\n\n"
            + "{\"id\":\"r#3\",\"outcome\":\"returned\"}\n{\"id\":\"r#4\",\"outcome\":\"returned\"}\n");

        // Without restarts: one segment; the case without a reference runs too (for the state it leaves), uncompared
        assertThat(VerifyStep.segments(dir)).singleElement().satisfies(segment -> {
            assertThat(segment).extracting(e -> e.get("id")).containsExactly("r#1", "r#2", "r#3", "r#4");
            assertThat(segment.get(1)).containsEntry("expected", null);
        });

        // r#2 timed out: not replayed, and the cases after it ran in a new JVM
        Files.writeString(dir.resolve(CharacterizeStep.RESTARTS_FILE), "[\"r#2\", \"r#4\"]");
        List<List<Map<String, Object>>> segments = VerifyStep.segments(dir);
        assertThat(segments).hasSize(2);
        assertThat(segments.get(0)).extracting(e -> e.get("id")).containsExactly("r#1");
        assertThat(segments.get(1)).extracting(e -> e.get("id")).containsExactly("r#3", "r#4");
        assertThat(segments.get(1).get(0)).containsEntry("args", List.of(3L))
            .containsEntry("expected", "{\"id\":\"r#3\",\"outcome\":\"returned\"}");
    }

    @Test
    void casesThatCalledARemoteService_areNotReplayed(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve(CharacterizeStep.CASES_FILE), String.join("\n",
            "{\"id\":\"r#1\",\"args\":[1]}", "{\"id\":\"r#2\",\"args\":[2]}", "{\"id\":\"r#3\",\"args\":[3]}"));
        Files.writeString(dir.resolve(CharacterizeStep.GOLDEN_FILE), "{\"id\":\"r#1\",\"outcome\":\"returned\"}\n");
        Files.writeString(dir.resolve(CharacterizeStep.EXTERNAL_FILE), "[\"r#2\"]");

        assertThat(VerifyStep.segments(dir)).singleElement().satisfies(segment ->
            assertThat(segment).extracting(e -> e.get("id")).containsExactly("r#1", "r#3"));
    }

    @Test
    void extractionThatDoesNotCompile_showsTheErrors() {
        ExtractionReport report = new ExtractionReport("app", 3, 2, 2, List.of(), 0, 1, false, List.of("A.java:1: error: x"));

        assertThat(report.toMarkdown()).contains("**non**").contains("A.java:1: error: x").doesNotContain("Couplage restant");
    }
}
