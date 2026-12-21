package com.example.restaurant.presentation.rest;

import com.example.restaurant.application.RestaurantChatUseCase;
import com.example.restaurant.domain.model.AgentChatReply;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/agent")
public class RestaurantAgentChatController {

    private final RestaurantChatUseCase chatUseCase;

    public RestaurantAgentChatController(RestaurantChatUseCase chatUseCase) {
        this.chatUseCase = chatUseCase;
    }

    @PostMapping("/chat")
    public ChatAgentResponse chat(
            @Valid @RequestBody ChatAgentRequest request,
            Principal principal,
            @RequestHeader(value = HttpHeaders.ACCEPT_LANGUAGE, required = false)
                    String acceptLanguage) {
        String explicitLang =
                (request.language() != null && !request.language().isBlank())
                        ? request.language()
                        : acceptLanguage;
        AgentChatReply reply =
                chatUseCase.askAgent(
                        principal.getName(),
                        request.message(),
                        request.city(),
                        request.zone(),
                        explicitLang);
        return ChatAgentResponse.fromDomain(reply);
    }
}
