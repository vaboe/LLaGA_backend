package com.llaga.llagabackend.controller;

import com.llaga.llagabackend.service.AskService;
import com.llaga.llagabackend.service.dto.AskRequest;
import com.llaga.llagabackend.service.dto.AskResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping
public class AskController {

    @Autowired
    private AskService askService;

    /**
     * 自然语言问答入口
     */
    @PostMapping("/ask")
    public AskResponse ask(@RequestBody AskRequest request) {
        return askService.ask(request.getQuestion(), request.getTask());
    }
}
