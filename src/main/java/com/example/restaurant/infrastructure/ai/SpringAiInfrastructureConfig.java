package com.example.restaurant.infrastructure.ai;

import com.google.genai.Client;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.AbstractEmbeddingModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.ai.embedding.EmbeddingResponseMetadata;
import org.springframework.ai.google.genai.GoogleGenAiChatModel;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.google.genai.embedding.GoogleGenAiEmbeddingConnectionDetails;
import org.springframework.ai.google.genai.text.GoogleGenAiTextEmbeddingModel;
import org.springframework.ai.google.genai.text.GoogleGenAiTextEmbeddingOptions;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class SpringAiInfrastructureConfig {

    @Bean
    @ConditionalOnMissingBean(EmbeddingModel.class)
    public EmbeddingModel embeddingModel(
            @Value("${app.ai.gemini.api-key:}") String geminiApiKey,
            @Value("${app.ai.gemini.embedding-model:gemini-embedding-001}") String modelName,
            @Value("${app.vector-store.dimensions:768}") int dimensions,
            ObjectProvider<MicrometerLlmUsageTracker> trackerProvider) {
        Objects.requireNonNull(trackerProvider);
        BiConsumer<Boolean, Integer> recorder =
                (live, tokens) -> {
                    MicrometerLlmUsageTracker tracker = trackerProvider.getIfAvailable();
                    if (tracker != null) {
                        tracker.recordEmbeddingCall(live, tokens);
                    }
                };

        DeterministicMultilingualEmbeddingModel fallback =
                new DeterministicMultilingualEmbeddingModel(dimensions);
        if (geminiApiKey != null && !geminiApiKey.isBlank()) {
            GoogleGenAiEmbeddingConnectionDetails connectionDetails =
                    GoogleGenAiEmbeddingConnectionDetails.builder()
                            .apiKey(geminiApiKey.trim())
                            .build();
            GoogleGenAiTextEmbeddingOptions options =
                    GoogleGenAiTextEmbeddingOptions.builder()
                            .model(modelName)
                            .dimensions(dimensions)
                            .build();
            GoogleGenAiTextEmbeddingModel primary =
                    new GoogleGenAiTextEmbeddingModel(connectionDetails, options);
            return wrapWithFallbackAndTelemetry(primary, fallback, dimensions, true, recorder);
        }
        return wrapWithFallbackAndTelemetry(fallback, fallback, dimensions, false, recorder);
    }

    static EmbeddingModel wrapWithFallbackAndTelemetry(
            EmbeddingModel primary,
            EmbeddingModel fallback,
            int dimensions,
            boolean livePrimary,
            BiConsumer<Boolean, Integer> recorder) {
        return new AbstractEmbeddingModel() {
            @Override
            public float[] embed(Document document) {
                try {
                    float[] vector = primary.embed(document);
                    recorder.accept(livePrimary, estimateDocTokens(document));
                    return vector;
                } catch (RuntimeException ex) {
                    recorder.accept(false, 0);
                    return fallback.embed(document);
                }
            }

            @Override
            public EmbeddingResponse call(EmbeddingRequest request) {
                try {
                    EmbeddingResponse response = primary.call(request);
                    recorder.accept(livePrimary, extractEmbeddingTokens(request, response));
                    return response;
                } catch (RuntimeException ex) {
                    recorder.accept(false, 0);
                    return fallback.call(request);
                }
            }

            @Override
            public int dimensions() {
                return dimensions;
            }
        };
    }

    private static int estimateDocTokens(Document doc) {
        String text = (doc != null && doc.getText() != null) ? doc.getText() : "";
        return Math.max(1, text.length() / 4);
    }

    private static int extractEmbeddingTokens(
            EmbeddingRequest request, EmbeddingResponse response) {
        EmbeddingResponseMetadata meta = response.getMetadata();
        Usage usage = meta != null ? meta.getUsage() : null;
        if (usage != null && usage.getTotalTokens() != null && usage.getTotalTokens() > 0) {
            return usage.getTotalTokens();
        }
        List<String> instructions = request.getInstructions();
        int chars = instructions.stream().filter(Objects::nonNull).mapToInt(String::length).sum();
        return Math.max(1, chars / 4);
    }

    @Bean
    @ConditionalOnMissingBean(VectorStore.class)
    public VectorStore vectorStore(
            EmbeddingModel embeddingModel,
            ObjectProvider<JdbcTemplate> jdbcTemplateProvider,
            @Value("${app.vector-store.type:simple}") String vectorStoreType,
            @Value("${app.vector-store.dimensions:768}") int dimensions) {
        if ("pgvector".equalsIgnoreCase(vectorStoreType)) {
            JdbcTemplate jdbcTemplate = jdbcTemplateProvider.getIfAvailable();
            if (jdbcTemplate == null) {
                throw new IllegalStateException(
                        "JdbcTemplate is required when app.vector-store.type=pgvector");
            }
            return PgVectorStore.builder(jdbcTemplate, embeddingModel)
                    .dimensions(dimensions)
                    .initializeSchema(true)
                    .build();
        }
        return SimpleVectorStore.builder(embeddingModel).build();
    }

    @Bean
    @ConditionalOnMissingBean(ChatModel.class)
    @ConditionalOnProperty(prefix = "app.ai.gemini", name = "api-key")
    public ChatModel googleGenAiChatModel(
            @Value("${app.ai.gemini.api-key}") String geminiApiKey,
            @Value("${app.ai.gemini.chat-model:gemini-3.5-flash-lite}") String chatModelName,
            @Value("${app.ai.gemini.temperature:0.3}") double temperature) {
        Client client = Client.builder().apiKey(geminiApiKey.trim()).build();
        GoogleGenAiChatOptions options =
                GoogleGenAiChatOptions.builder()
                        .model(chatModelName)
                        .temperature(temperature)
                        .build();
        return GoogleGenAiChatModel.builder().genAiClient(client).options(options).build();
    }
}
