package com.llaga.llagabackend.service;

import com.llaga.llagabackend.model.GraphNodeDTO;
import com.llaga.llagabackend.model.GraphRelationshipDTO;
import com.llaga.llagabackend.model.LlmChatRequest;
import com.llaga.llagabackend.model.LlmChatResponse;
import com.llaga.llagabackend.service.dto.AskResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.neo4j.driver.types.Node;
import org.neo4j.driver.types.Relationship;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class AskService {

    private static final Logger log = LoggerFactory.getLogger(AskService.class);

    @Autowired
    private Neo4jClient neo4jClient;

    @Autowired
    private LlmApiClient llmApiClient;

    @Value("${llm.model:}")
    private String llmModel;

    @Value("${llm.max-tokens:128}")
    private Integer llmMaxTokens;

    @Value("${llm.temperature:0.7}")
    private Double llmTemperature;

    @Value("${llm.top-p:0.9}")
    private Double llmTopP;

    private static final Pattern NAME_PATTERN = Pattern.compile("([\u4e00-\u9fa5A-Za-z0-9_]+)");

    public AskResponse ask(String question, String task) {
        if (!StringUtils.hasText(question)) {
            return AskResponse.empty("Question cannot be empty");
        }

        String normalizedTask = normalizeTask(task);
        List<String> names = extractNames(question);
        String nameA = names.size() > 0 ? names.get(0) : null;
        String nameB = names.size() > 1 ? names.get(1) : null;

        String cypher = buildCypher(nameA, nameB);
        List<Map<String, Object>> records;
        try {
            records = new ArrayList<>(neo4jClient.query(cypher)
                    .bindAll(buildParams(nameA, nameB))
                    .fetch()
                    .all());
        } catch (Exception e) {
            log.error("Neo4j query failed, cypher={}, question={}", cypher, question, e);
            return AskResponse.empty("Graph query failed. Please check the database or node data. Error: " + e.getMessage());
        }

        Map<Long, GraphNodeDTO> nodeMap = new LinkedHashMap<>();
        List<GraphRelationshipDTO> rels = new ArrayList<>();

        for (Map<String, Object> row : records) {
            addNode(nodeMap, (Node) row.get("a"));
            addNode(nodeMap, (Node) row.get("b"));
            Relationship rel = (Relationship) row.get("r");
            if (rel != null) {
                double weight = rel.containsKey("weight") ? rel.get("weight").asDouble() : 1.0;
                Long srcId = parseElementId(rel.startNodeElementId());
                Long tgtId = parseElementId(rel.endNodeElementId());
                rels.add(new GraphRelationshipDTO(srcId, tgtId, weight));
            }
        }

        String prompt = buildPrompt(question, new ArrayList<>(nodeMap.values()), rels, cypher, normalizedTask);

        LlmChatRequest chatReq = new LlmChatRequest();
        chatReq.setModel(llmModel);
        chatReq.setPrompt(prompt);
        chatReq.setMax_tokens(llmMaxTokens != null ? llmMaxTokens : 128);
        chatReq.setTemperature(llmTemperature != null ? llmTemperature : 0.7);
        chatReq.setTop_p(llmTopP != null ? llmTopP : 0.9);
        chatReq.setTask(normalizedTask);
        LlmChatResponse chatResp = llmApiClient.chat(chatReq);
        String answer = chatResp != null ? StringUtils.trimWhitespace(chatResp.getAnswer()) : "";
        if (!StringUtils.hasText(answer)) {
            answer = "Answer is empty. Check LLM service logs or model output.";
        }

        AskResponse resp = new AskResponse();
        resp.setAnswer(answer);
        resp.setNodes(new ArrayList<>(nodeMap.values()));
        resp.setLinks(rels);
        return resp;
    }

    private List<String> extractNames(String question) {
        List<String> result = new ArrayList<>();
        Matcher m = NAME_PATTERN.matcher(question);
        while (m.find()) {
            String token = m.group(1);
            if (StringUtils.hasText(token) && token.length() > 1) {
                result.add(token);
            }
        }
        return result;
    }

    private String buildCypher(String nameA, String nameB) {
        if (StringUtils.hasText(nameA) && StringUtils.hasText(nameB)) {
            return "MATCH (a:GraphNode {name:$nameA})-[r]->(b:GraphNode {name:$nameB}) RETURN a,r,b LIMIT 20";
        }
        if (StringUtils.hasText(nameA)) {
            return "MATCH (a:GraphNode {name:$nameA})-[r]->(b:GraphNode) RETURN a,r,b LIMIT 30";
        }
        return "MATCH (a:GraphNode)-[r]->(b:GraphNode) RETURN a,r,b LIMIT 30";
    }

    private Map<String, Object> buildParams(String nameA, String nameB) {
        Map<String, Object> params = new HashMap<>();
        if (StringUtils.hasText(nameA)) {
            params.put("nameA", nameA);
        }
        if (StringUtils.hasText(nameB)) {
            params.put("nameB", nameB);
        }
        return params;
    }

    private void addNode(Map<Long, GraphNodeDTO> nodeMap, Node n) {
        if (n == null) return;
        Long id = parseElementId(n.elementId());
        if (!nodeMap.containsKey(id)) {
            String name = n.containsKey("name") ? n.get("name").asString() : String.valueOf(id);
            String type = n.containsKey("type") ? n.get("type").asString() : null;
            nodeMap.put(id, new GraphNodeDTO(id, name, type));
        }
    }

    private Long parseElementId(String elementId) {
        if (elementId != null) {
            try {
                return Long.parseLong(elementId);
            } catch (NumberFormatException ignored) {
                return (long) Math.abs(elementId.hashCode());
            }
        }
        return -1L;
    }

    private String buildPrompt(String question, List<GraphNodeDTO> nodes, List<GraphRelationshipDTO> rels, String cypher, String task) {
        StringBuilder sb = new StringBuilder();
        sb.append("You are a graph QA assistant. Base every reply strictly on the provided nodes and edges. Do not fabricate.\n");
        sb.append("Task: ").append(taskLabel(task)).append("\n");
        sb.append("Question: ").append(question).append("\n");
        sb.append("Cypher: ").append(cypher).append("\n");
        sb.append("Nodes: ");
        nodes.forEach(n -> sb.append(String.format("[id:%s name:%s type:%s] ", n.getId(), n.getName(), n.getType())));
        sb.append("\nEdges: ");
        rels.forEach(r -> sb.append(String.format("[source:%s target:%s weight:%s] ", r.getSource(), r.getTarget(), r.getWeight())));
        sb.append("\nAnswer in <=3 sentences:\n");
        sb.append("1) State the conclusion directly;\n");
        sb.append("2) Cite nodes/edges as evidence and include weights when helpful;\n");
        sb.append("3) If information is insufficient, say so explicitly without inventing facts.\n");
        return sb.toString();
    }

    private String normalizeTask(String task) {
        if (!StringUtils.hasText(task)) {
            return "node";
        }
        String t = task.toLowerCase();
        if (t.contains("link")) {
            return "link";
        }
        if (t.contains("desc")) {
            return "nd";
        }
        return "node";
    }

    private String taskLabel(String task) {
        return switch (task) {
            case "link" -> "Link prediction";
            case "nd" -> "Node description";
            default -> "Node classification";
        };
    }
}
