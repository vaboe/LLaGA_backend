package com.llaga.llagabackend.controller;

import com.llaga.llagabackend.model.GraphNode;
import com.llaga.llagabackend.model.GraphNodeDTO;
import com.llaga.llagabackend.model.GraphRelationshipDTO;
import com.llaga.llagabackend.repository.GraphNodeRepository;
import org.neo4j.driver.Record;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Graph data endpoints.
 */
@RestController
@RequestMapping("/graph")
public class GraphController {

    @Autowired
    private GraphNodeRepository graphNodeRepository;
    @Autowired
    private Neo4jClient neo4jClient;

    /**
     * Return all nodes and links.
     */
    @GetMapping("/all")
    public Map<String, Object> getALLGraph() {
        // nodes
        List<GraphNode> nodes = graphNodeRepository.findAllNodes();
        List<GraphNodeDTO> nodeDTOs = new ArrayList<>();
        for (GraphNode node : nodes) {
            nodeDTOs.add(new GraphNodeDTO(node.getId(), node.getName(), node.getType()));
        }

        // relationships via Neo4jClient mapping
        List<GraphRelationshipDTO> relationshipDTOs = new ArrayList<>(neo4jClient
                .query("MATCH (a:GraphNode)-[r:CONNECTED_TO]->(b:GraphNode) " +
                        "RETURN id(a) AS source, id(b) AS target, coalesce(r.weight, 1.0) AS weight")
                .fetchAs(GraphRelationshipDTO.class)
                .mappedBy((typeSystem, record) -> mapRelationship(record))
                .all());

        Map<String, Object> result = new HashMap<>();
        result.put("nodes", nodeDTOs);
        result.put("links", relationshipDTOs);
        return result;
    }

    private GraphRelationshipDTO mapRelationship(Record record) {
        Long source = record.get("source").asLong();
        Long target = record.get("target").asLong();
        Double weight = record.get("weight").isNull() ? 1.0 : record.get("weight").asDouble();
        return new GraphRelationshipDTO(source, target, weight);
    }

    // Existing endpoints
    @GetMapping("/connected/{name}")
    public List<GraphNode> getConnectedNodes(@PathVariable String name) {
        return graphNodeRepository.findConnectedNodes(name);
    }

    @PostMapping("/add")
    public GraphNode addNode(@RequestBody GraphNode node) {
        return graphNodeRepository.save(node);
    }

    @PostMapping("/connect")
    public String connectNodes(@RequestParam String from,
                               @RequestParam String to,
                               @RequestParam Double weight) {
        graphNodeRepository.createRelationship(from, to, weight);
        return "Relationship created successfully!";
    }
}
