package com.llaga.llagabackend.model;

import lombok.*;
import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.GeneratedValue;
import org.springframework.data.neo4j.core.schema.Relationship;

import java.util.List;

@Node("GraphNode")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GraphNode {

    @Id
    @GeneratedValue
    private Long id;

    private String name;
    private String type;

    @Relationship(type = "CONNECTED_TO", direction = Relationship.Direction.OUTGOING)
    private List<GraphRelationship> relations;
}
