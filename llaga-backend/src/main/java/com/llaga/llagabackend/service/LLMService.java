package com.llaga.llagabackend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class LLMService {

    @Value("${llm.api-url}")
    private String apiUrl;

    @Value("${llm.model}")
    private String modelName;

    @Value("${llm.temperature:0.7}")
    private double temperature;

    @Value("${llm.max-tokens:256}")
    private int maxTokens;

    private final RestTemplate restTemplate = new RestTemplate();

    /**
     * 调用外部模型服务，返回文本答案
     */
    public String call(String prompt) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> body = new HashMap<>();
        body.put("model", modelName);
        // chat/completions 规范
        List<Map<String, String>> messages = new ArrayList<>();
        Map<String, String> user = new HashMap<>();
        user.put("role", "user");
        user.put("content", prompt);
        messages.add(user);
        body.put("messages", messages);
        body.put("temperature", temperature);
        body.put("max_tokens", maxTokens);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
        ResponseEntity<Map<String, Object>> resp = restTemplate.exchange(
                apiUrl,
                HttpMethod.POST,
                entity,
                new ParameterizedTypeReference<Map<String, Object>>() {
                });

        if (resp.getStatusCode().is2xxSuccessful() && resp.getBody() != null) {
            Map<String, Object> map = resp.getBody();
            String ans = extractAnswer(map);
            if (ans != null) return ans;
        }
        return "LLM调用失败或未返回内容";
    }

    /**
     * 兼容 chat/completions 与 completions 的解包
     */
    private String extractAnswer(Map<String, Object> map) {
        Object direct = map.get("answer");
        if (direct != null) return direct.toString();

        Object choices = map.get("choices");
        if (choices instanceof List<?> list && !list.isEmpty()) {
            Object first = list.get(0);
            if (first instanceof Map<?, ?> choice) {
                Object text = choice.get("text"); // completions
                if (text != null && !text.toString().isEmpty()) return text.toString();
                Object msg = choice.get("message"); // chat.completion
                if (msg instanceof Map<?, ?> msgMap) {
                    Object content = msgMap.get("content");
                    if (content != null && !content.toString().isEmpty()) return content.toString();
                }
            }
        }
        return null;
    }
}
