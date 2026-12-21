package com.example.restaurant.domain.model;

import java.time.Instant;
import java.util.Objects;

/**
 * Pure domain value object representing real-time LLM & Embedding usage, token consumption,
 * latency, fallback counts, and estimated USD cost.
 */
public record LlmUsageSnapshot(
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

    public LlmUsageSnapshot {
        if (chatModel == null || chatModel.isBlank()) {
            throw new DomainValidationException("chatModel must not be blank");
        }
        if (embeddingModel == null || embeddingModel.isBlank()) {
            throw new DomainValidationException("embeddingModel must not be blank");
        }
        Objects.requireNonNull(lastUpdatedAt, "lastUpdatedAt must not be null");
    }
}
