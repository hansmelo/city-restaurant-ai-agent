package com.example.restaurant.presentation.rest;

import com.example.restaurant.application.LlmUsageMonitoringUseCase;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/monitoring")
public class LlmMonitoringController {

    private final LlmUsageMonitoringUseCase monitoringUseCase;

    public LlmMonitoringController(LlmUsageMonitoringUseCase monitoringUseCase) {
        this.monitoringUseCase = monitoringUseCase;
    }

    @GetMapping("/llm-usage")
    public LlmUsageResponse getLlmUsage() {
        return LlmUsageResponse.fromDomain(monitoringUseCase.getUsageSnapshot());
    }
}
