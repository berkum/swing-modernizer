package io.github.berkum.modernizer.ai;

import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.sun.net.httpserver.HttpServer;
import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.ModernizerException;
import io.github.berkum.modernizer.run.Json;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The gateway against a local stand-in of the Messages API: no real call, no credentials. */
class AnthropicAiGatewayTest {

    private static final String MODEL = "claude-opus-5-5";
    private static final AiRequest REQUEST = new AiRequest("classify-class", "You classify Java classes.",
        "class Order {}", 2048);

    private HttpServer server;
    private final List<JsonNode> requests = new ArrayList<>();
    private volatile String stopReason = "end_turn";

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/messages", exchange -> {
            requests.add(Json.MAPPER.readTree(exchange.getRequestBody().readAllBytes()));
            byte[] body = """
                {"id": "msg_test", "type": "message", "role": "assistant", "model": "%s",
                 "content": [{"type": "text", "text": "domain"}, {"type": "text", "text": " logic"}],
                 "stop_reason": "%s", "stop_sequence": null,
                 "usage": {"input_tokens": 120, "output_tokens": 7,
                           "cache_creation_input_tokens": 30, "cache_read_input_tokens": 40}}
                """.formatted(MODEL, stopReason).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private AnthropicAiGateway gateway() {
        return new AnthropicAiGateway(AnthropicOkHttpClient.builder()
            .baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
            .apiKey("test-key")
            .maxRetries(0)
            .build(), MODEL);
    }

    @Test
    void request_carriesTheModelTheInstructionsThePromptAndTheOutputLimit() {
        gateway().complete(REQUEST);

        assertThat(requests).hasSize(1);
        JsonNode sent = requests.getFirst();
        assertThat(sent.get("model").asString()).isEqualTo(MODEL);
        assertThat(sent.get("max_tokens").asLong()).isEqualTo(REQUEST.maxOutputTokens());
        assertThat(sent.get("system").asString()).isEqualTo(REQUEST.system());
        assertThat(sent.get("messages").get(0).get("role").asString()).isEqualTo("user");
        assertThat(sent.get("messages").get(0).get("content").asString()).isEqualTo(REQUEST.prompt());
    }

    @Test
    void response_joinsTheTextBlocks_andReportsEveryKindOfToken() {
        AiResponse response = gateway().complete(REQUEST);

        assertThat(response.text()).isEqualTo("domain logic");
        assertThat(response.usage()).isEqualTo(new AiUsage(MODEL, 120, 7, 30, 40));
    }

    @Test
    void refusalOfTheModel_isReportedNamingThePurposeOfTheCall() {
        stopReason = "refusal";

        assertThatThrownBy(() -> gateway().complete(REQUEST))
            .isInstanceOfSatisfying(ModernizerException.class, e -> {
                assertThat(e.exitCode()).isEqualTo(ExitCode.FAILURE);
                assertThat(e.getMessage()).isEqualTo(String.format(AnthropicAiGateway.MSG_REFUSED, REQUEST.purpose()));
            });
    }
}
