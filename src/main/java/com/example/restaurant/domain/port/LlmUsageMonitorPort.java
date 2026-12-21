package com.example.restaurant.domain.port;

import com.example.restaurant.domain.model.LlmUsageSnapshot;

/** Port for reading aggregated LLM and Embedding usage telemetry. */
public interface LlmUsageMonitorPort {

    LlmUsageSnapshot currentSnapshot();
}
