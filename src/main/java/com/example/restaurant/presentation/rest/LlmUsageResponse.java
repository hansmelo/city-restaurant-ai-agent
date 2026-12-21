package com.example.restaurant.presentation.rest;

import com.example.restaurant.domain.model.LlmUsageSnapshot;
import java.time.Instant;

public record LlmUsageResponse(
        String chatModel,
        String embeddingModel,
        boolean liveGeminiActive,
        long liveChatRequests,
        long fallbackChatRequests,
        long failedChatRequests,
        long embeddingCalls,
        long promptTokens,
        long completionTokens,
        long totalTokens,
        long embeddingTokens,
        double averageLatencyMs,
        double lastLatencyMs,
        double estimatedCostUsd,
        Instant lastUpdatedAt) {

    public static LlmUsageResponse fromDomain(LlmUsageSnapshot snapshot) {
        return new LlmUsageResponse(
                snapshot.chatModel(),
                snapshot.embeddingModel(),
                snapshot.liveGeminiActive(),
                snapshot.liveChatRequests(),
                snapshot.fallbackChatRequests(),
                snapshot.failedChatRequests(),
                snapshot.embeddingCalls(),
                snapshot.promptTokens(),
                snapshot.completionTokens(),
                snapshot.totalTokens(),
                snapshot.embeddingTokens(),
                snapshot.averageLatencyMs(),
                snapshot.lastLatencyMs(),
                snapshot.estimatedCostUsd(),
                snapshot.lastUpdatedAt());
    }
}
