package com.llaga.llagabackend.service;

import com.llaga.llagabackend.model.LlmChatRequest;
import com.llaga.llagabackend.model.LlmChatResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Service
public class LlmApiClient {

    private static final Logger log = LoggerFactory.getLogger(LlmApiClient.class);

    private final RestTemplate restTemplate;

    @Value("${llm.api-url:http://127.0.0.1:8000/chat}")
    private String llmApiUrl;

    public LlmApiClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public LlmChatResponse chat(LlmChatRequest request) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<LlmChatRequest> entity = new HttpEntity<>(request, headers);
        try {
            LlmChatResponse resp = restTemplate.postForObject(llmApiUrl, entity, LlmChatResponse.class);
            return resp != null ? resp : new LlmChatResponse();
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            log.error("LLM API error, status={}, body={}", status, ex.getResponseBodyAsString(), ex);
            LlmChatResponse resp = new LlmChatResponse();
            resp.setAnswer(String.format("LLM 调用失败(%d): %s", status, ex.getStatusText()));
            return resp;
        } catch (RestClientException ex) {
            log.error("LLM API request exception", ex);
            LlmChatResponse resp = new LlmChatResponse();
            resp.setAnswer("LLM 调用异常: " + ex.getMessage());
            return resp;
        }
    }
}
