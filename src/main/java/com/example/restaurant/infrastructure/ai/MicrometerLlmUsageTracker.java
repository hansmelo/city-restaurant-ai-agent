package com.example.restaurant.infrastructure.ai;

import com.example.restaurant.domain.model.LlmUsageSnapshot;
import com.example.restaurant.domain.port.LlmUsageMonitorPort;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.DoubleAdder;
import java.util.function.Supplier;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Thread-safe LLM & Embedding telemetry tracker implementing LlmUsageMonitorPort and publishing
 * counters and latency timers to Spring Boot Actuator's Micrometer MeterRegistry.
 */
@Component
public class MicrometerLlmUsageTracker implements LlmUsageMonitorPort {

    // Gemini 2.5 Flash & Embedding reference rates (USD per 1M tokens)
    private static final double PROMPT_COST_PER_MILLION_USD = 0.15;
    private static final double COMPLETION_COST_PER_MILLION_USD = 0.60;
    private static final double EMBEDDING_COST_PER_MILLION_USD = 0.02;

    private final Supplier<MeterRegistry> meterRegistrySupplier;
    private final Clock clock;
    private final String configuredChatModel;
    private final String configuredEmbeddingModel;
    private final boolean liveGeminiConfigured;

    private final AtomicLong liveChatRequests = new AtomicLong();
    private final AtomicLong fallbackChatRequests = new AtomicLong();
    private final AtomicLong failedChatRequests = new AtomicLong();
    private final AtomicLong embeddingCalls = new AtomicLong();
    private final AtomicLong promptTokens = new AtomicLong();
    private final AtomicLong completionTokens = new AtomicLong();
    private final AtomicLong totalTokens = new AtomicLong();
    private final AtomicLong embeddingTokens = new AtomicLong();
    private final DoubleAdder totalChatLatencyMs = new DoubleAdder();
    private final AtomicReference<Double> lastChatLatencyMs = new AtomicReference<>(0.0);
    private final AtomicReference<Instant> lastUpdatedAt;

    @Autowired
    public MicrometerLlmUsageTracker(
            ObjectProvider<MeterRegistry> meterRegistryProvider,
            Clock clock,
            @Value("${app.ai.gemini.api-key:}") String geminiApiKey,
            @Value("${app.ai.gemini.chat-model:gemini-3.5-flash-lite}") String chatModel,
            @Value("${app.ai.gemini.embedding-model:gemini-embedding-001}") String embeddingModel) {
        this(
                Objects.requireNonNull(meterRegistryProvider)::getIfAvailable,
                clock,
                geminiApiKey != null && !geminiApiKey.isBlank(),
                chatModel,
                embeddingModel);
    }

    MicrometerLlmUsageTracker(
            Supplier<MeterRegistry> meterRegistrySupplier,
            Clock clock,
            boolean liveGeminiConfigured,
            String configuredChatModel,
            String configuredEmbeddingModel) {
        this.meterRegistrySupplier = Objects.requireNonNull(meterRegistrySupplier);
        this.clock = Objects.requireNonNull(clock);
        this.liveGeminiConfigured = liveGeminiConfigured;
        this.configuredChatModel =
                liveGeminiConfigured ? configuredChatModel : "local-bilingual-fallback";
        this.configuredEmbeddingModel =
                liveGeminiConfigured
                        ? configuredEmbeddingModel
                        : "deterministic-multilingual-local";
        this.lastUpdatedAt = new AtomicReference<>(Instant.now(this.clock));
    }

    public ChatResponse trackChatCall(Supplier<ChatResponse> call) {
        long startNanos = System.nanoTime();
        try {
            ChatResponse response = call.get();
            double elapsedMs = nanosToMillis(System.nanoTime() - startNanos);
            recordSuccessfulChat(response, elapsedMs);
            return response;
        } catch (RuntimeException ex) {
            double elapsedMs = nanosToMillis(System.nanoTime() - startNanos);
            recordFailedChat(elapsedMs);
            throw ex;
        }
    }

    public void recordFallbackChat() {
        fallbackChatRequests.incrementAndGet();
        lastUpdatedAt.set(Instant.now(clock));
        MeterRegistry registry = meterRegistrySupplier.get();
        if (registry != null) {
            registry.counter(
                            "llm.chat.requests",
                            "mode",
                            "fallback",
                            "status",
                            "success",
                            "model",
                            "local-bilingual-fallback")
                    .increment();
        }
    }

    public void recordEmbeddingCall(boolean liveMode, int estimatedTokens) {
        int safeTokens = Math.max(estimatedTokens, 0);
        embeddingCalls.incrementAndGet();
        if (liveMode) {
            embeddingTokens.addAndGet(safeTokens);
        }
        lastUpdatedAt.set(Instant.now(clock));
        MeterRegistry registry = meterRegistrySupplier.get();
        if (registry != null) {
            String modeTag = liveMode ? "live" : "fallback";
            registry.counter(
                            "llm.embedding.calls",
                            "mode",
                            modeTag,
                            "model",
                            configuredEmbeddingModel)
                    .increment();
            if (liveMode && safeTokens > 0) {
                registry.counter("llm.tokens.embedding", "model", configuredEmbeddingModel)
                        .increment(safeTokens);
            }
        }
    }

    @Override
    public LlmUsageSnapshot currentSnapshot() {
        long liveCount = liveChatRequests.get();
        long pTokens = promptTokens.get();
        long cTokens = completionTokens.get();
        long tTokens = totalTokens.get();
        long eTokens = embeddingTokens.get();
        double avgLatency = liveCount > 0 ? (totalChatLatencyMs.sum() / liveCount) : 0.0;
        double estCost =
                (pTokens * PROMPT_COST_PER_MILLION_USD
                                + cTokens * COMPLETION_COST_PER_MILLION_USD
                                + eTokens * EMBEDDING_COST_PER_MILLION_USD)
                        / 1_000_000.0;

        return new LlmUsageSnapshot(
                configuredChatModel,
                configuredEmbeddingModel,
                liveGeminiConfigured,
                liveCount,
                fallbackChatRequests.get(),
                failedChatRequests.get(),
                embeddingCalls.get(),
                pTokens,
                cTokens,
                tTokens,
                eTokens,
                roundTwoDecimals(avgLatency),
                roundTwoDecimals(lastChatLatencyMs.get()),
                roundSixDecimals(estCost),
                lastUpdatedAt.get());
    }

    private void recordSuccessfulChat(ChatResponse response, double elapsedMs) {
        liveChatRequests.incrementAndGet();
        totalChatLatencyMs.add(elapsedMs);
        lastChatLatencyMs.set(elapsedMs);
        lastUpdatedAt.set(Instant.now(clock));

        ChatResponseMetadata meta = response != null ? response.getMetadata() : null;
        Usage usage = meta != null ? meta.getUsage() : null;
        int p = (usage != null && usage.getPromptTokens() != null) ? usage.getPromptTokens() : 0;
        int c =
                (usage != null && usage.getCompletionTokens() != null)
                        ? usage.getCompletionTokens()
                        : 0;
        int rawTotal =
                (usage != null && usage.getTotalTokens() != null) ? usage.getTotalTokens() : 0;
        int tot = rawTotal > 0 ? rawTotal : (p + c);

        promptTokens.addAndGet(p);
        completionTokens.addAndGet(c);
        totalTokens.addAndGet(tot);

        MeterRegistry registry = meterRegistrySupplier.get();
        if (registry != null) {
            registry.counter(
                            "llm.chat.requests",
                            "mode",
                            "live",
                            "status",
                            "success",
                            "model",
                            configuredChatModel)
                    .increment();
            registry.counter("llm.tokens.prompt", "model", configuredChatModel).increment(p);
            registry.counter("llm.tokens.completion", "model", configuredChatModel).increment(c);
            registry.counter("llm.tokens.total", "model", configuredChatModel).increment(tot);
            Timer.builder("llm.chat.latency")
                    .tag("model", configuredChatModel)
                    .register(registry)
                    .record(Duration.ofNanos((long) (elapsedMs * 1_000_000.0)));
        }
    }

    private void recordFailedChat(double elapsedMs) {
        failedChatRequests.incrementAndGet();
        lastChatLatencyMs.set(elapsedMs);
        lastUpdatedAt.set(Instant.now(clock));
        MeterRegistry registry = meterRegistrySupplier.get();
        if (registry != null) {
            registry.counter(
                            "llm.chat.requests",
                            "mode",
                            "live",
                            "status",
                            "error",
                            "model",
                            configuredChatModel)
                    .increment();
        }
    }

    private static double nanosToMillis(long nanos) {
        return Math.max(nanos, 0L) / 1_000_000.0;
    }

    private static double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private static double roundSixDecimals(double value) {
        return Math.round(value * 1_000_000.0) / 1_000_000.0;
    }
}
