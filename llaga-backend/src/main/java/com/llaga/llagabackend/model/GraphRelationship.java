package com.llaga.llagabackend.model;

import lombok.*;
import org.springframework.data.neo4j.core.schema.*;

@RelationshipProperties  // 关系实体
@Data
@AllArgsConstructor
@NoArgsConstructor
public class GraphRelationship {

    @Id
    @GeneratedValue
    private Long id;

    @TargetNode
    private GraphNode target;

    private String type;     // 关系类型，例如 CONNECTED_TO
    private Double weight;   // LLaGA 推理得到的权重、相似度等
}
