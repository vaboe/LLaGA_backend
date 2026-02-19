package com.llaga.llagabackend.controller;

import com.llaga.llagabackend.service.AskService;
import com.llaga.llagabackend.service.dto.AskResponse;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 兼容前端 /chat/query 调用，内部复用 AskService。
 */
@RestController
@RequestMapping("/chat")
@CrossOrigin(origins = "*")
public class ChatController {

    @Autowired
    private AskService askService;

    @PostMapping("/query")
    public AskResponse query(@RequestBody ChatQueryRequest request) {
        String question = request.getQuery();
        return askService.ask(question, request.getTask());
    }

    @Data
    public static class ChatQueryRequest {
        private String query;
        private String task;
    }
}
