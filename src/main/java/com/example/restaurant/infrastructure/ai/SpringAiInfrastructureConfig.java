package com.example.restaurant.infrastructure.ai;

import com.google.genai.Client;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.AbstractEmbeddingModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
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
            @Value("${app.vector-store.dimensions:768}") int dimensions) {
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
            return wrapWithFallback(primary, fallback, dimensions);
        }
        return fallback;
    }

    static EmbeddingModel wrapWithFallback(
            EmbeddingModel primary, EmbeddingModel fallback, int dimensions) {
        return new AbstractEmbeddingModel() {
            @Override
            public float[] embed(Document document) {
                try {
                    return primary.embed(document);
                } catch (RuntimeException ex) {
                    return fallback.embed(document);
                }
            }

            @Override
            public EmbeddingResponse call(EmbeddingRequest request) {
                try {
                    return primary.call(request);
                } catch (RuntimeException ex) {
                    return fallback.call(request);
                }
            }

            @Override
            public int dimensions() {
                return dimensions;
            }
        };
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
            @Value("${app.ai.gemini.chat-model:gemini-2.5-flash}") String chatModelName,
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
