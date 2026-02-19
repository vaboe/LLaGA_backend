package com.llaga.llagabackend.controller;

import com.llaga.llagabackend.model.LlmChatRequest;
import com.llaga.llagabackend.model.LlmChatResponse;
import com.llaga.llagabackend.service.LlmApiClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/llm")
public class LlmController {

    private final LlmApiClient llmApiClient;

    public LlmController(LlmApiClient llmApiClient) {
        this.llmApiClient = llmApiClient;
    }

    @PostMapping("/chat")
    public LlmChatResponse chat(@RequestBody LlmChatRequest request) {
        return llmApiClient.chat(request);
    }
}

