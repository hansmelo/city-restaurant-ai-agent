package com.example.restaurant.application;

import com.example.restaurant.domain.model.AgentChatReply;
import com.example.restaurant.domain.model.AppLanguage;
import com.example.restaurant.domain.model.CityZone;
import com.example.restaurant.domain.model.DomainValidationException;
import com.example.restaurant.domain.port.RestaurantAiAgentPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Application use case coordinating bilingual chat turns with the Spring AI Restaurant Agent. */
@Service
public class RestaurantChatUseCase {

    private final RestaurantAiAgentPort agentPort;
    private final String defaultCity;

    public RestaurantChatUseCase(
            RestaurantAiAgentPort agentPort,
            @Value("${app.default-city:São Paulo}") String defaultCity) {
        this.agentPort = agentPort;
        this.defaultCity = defaultCity;
    }

    public AgentChatReply askAgent(
            String userId, String message, String city, String rawZone, String explicitLanguage) {
        if (userId == null || userId.isBlank()) {
            throw new DomainValidationException("Authenticated user id is required");
        }
        if (message == null || message.isBlank()) {
            throw new DomainValidationException("Chat message must not be blank");
        }
        String resolvedCity = (city == null || city.isBlank()) ? defaultCity : city.trim();
        AppLanguage language = AppLanguage.fromCodeOrDetect(explicitLanguage, message);
        CityZone zone =
                CityZone.parseFlexible(rawZone)
                        .or(() -> CityZone.detectInText(message))
                        .orElse(null);
        return agentPort.chat(userId, message.trim(), resolvedCity, zone, language);
    }
}
