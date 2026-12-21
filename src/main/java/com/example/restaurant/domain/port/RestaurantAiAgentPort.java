package com.example.restaurant.domain.port;

import com.example.restaurant.domain.model.AgentChatReply;
import com.example.restaurant.domain.model.AppLanguage;
import com.example.restaurant.domain.model.CityZone;

/** Port for conversational interaction with the Spring AI Restaurant & Favorites Agent. */
public interface RestaurantAiAgentPort {

    AgentChatReply chat(
            String userId, String message, String city, CityZone zoneFilter, AppLanguage language);
}
