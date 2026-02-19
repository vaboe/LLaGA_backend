package com.llaga.llagabackend.service.dto;

import com.llaga.llagabackend.model.GraphNodeDTO;
import com.llaga.llagabackend.model.GraphRelationshipDTO;
import lombok.Data;

import java.util.Collections;
import java.util.List;

@Data
public class AskResponse {
    private String answer;
    private List<GraphNodeDTO> nodes;
    private List<GraphRelationshipDTO> links;

    public static AskResponse empty(String message) {
        AskResponse resp = new AskResponse();
        resp.setAnswer(message);
        resp.setNodes(Collections.emptyList());
        resp.setLinks(Collections.emptyList());
        return resp;
    }
}
