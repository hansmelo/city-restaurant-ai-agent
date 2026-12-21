package com.example.restaurant.application;

import com.example.restaurant.domain.model.LlmUsageSnapshot;
import com.example.restaurant.domain.port.LlmUsageMonitorPort;
import java.util.Objects;
import org.springframework.stereotype.Service;

/** Application use case exposing real-time LLM and Vector Embedding usage metrics. */
@Service
public class LlmUsageMonitoringUseCase {

    private final LlmUsageMonitorPort monitorPort;

    public LlmUsageMonitoringUseCase(LlmUsageMonitorPort monitorPort) {
        this.monitorPort = Objects.requireNonNull(monitorPort);
    }

    public LlmUsageSnapshot getUsageSnapshot() {
        return monitorPort.currentSnapshot();
    }
}
