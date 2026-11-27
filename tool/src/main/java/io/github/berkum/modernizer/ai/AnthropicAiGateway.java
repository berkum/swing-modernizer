package io.github.berkum.modernizer.ai;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.Usage;
import io.github.berkum.modernizer.ExitCode;
import io.github.berkum.modernizer.ModernizerException;

import java.util.stream.Collectors;

/**
 * The model behind the Anthropic API. The credentials come from the environment
 * ({@code ANTHROPIC_API_KEY}, or a profile from {@code ant auth login}).
 */
public final class AnthropicAiGateway implements AiGateway {

    static final String MSG_REFUSED = "The model declined the request '%s'";

    private final AnthropicClient client;
    private final String model;

    public AnthropicAiGateway(AnthropicClient client, String model) {
        this.client = client;
        this.model = model;
    }

    public static AnthropicAiGateway fromEnvironment(String model) {
        return new AnthropicAiGateway(AnthropicOkHttpClient.fromEnv(), model);
    }

    @Override
    public AiResponse complete(AiRequest request) {
        Message message = client.messages().create(MessageCreateParams.builder()
            .model(model)
            .maxTokens(request.maxOutputTokens())
            .system(request.system())
            .addUserMessage(request.prompt())
            .build());
        if (message.stopReason().filter(StopReason.REFUSAL::equals).isPresent()) {
            throw new ModernizerException(ExitCode.FAILURE, String.format(MSG_REFUSED, request.purpose()));
        }
        String text = message.content().stream()
            .flatMap(block -> block.text().stream())
            .map(block -> block.text())
            .collect(Collectors.joining());
        return new AiResponse(text, usage(message.usage()));
    }

    private AiUsage usage(Usage usage) {
        return new AiUsage(model, usage.inputTokens(), usage.outputTokens(),
            usage.cacheCreationInputTokens().orElse(0L), usage.cacheReadInputTokens().orElse(0L));
    }
}
