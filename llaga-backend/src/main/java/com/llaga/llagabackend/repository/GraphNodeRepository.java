package com.llaga.llagabackend.repository;

import com.llaga.llagabackend.model.GraphNode;
import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository
public interface GraphNodeRepository extends Neo4jRepository<GraphNode, Long> {

    GraphNode findByName(String name); // 根据节点名称查询（返回单个）

    List<GraphNode> findAllByName(String name); // 名称相同的多个节点

    @Query("MATCH (n:GraphNode)-[:CONNECTED_TO]->(m:GraphNode) WHERE n.name = $name RETURN m")
    List<GraphNode> findConnectedNodes(String name);

    @Query("MATCH (a:GraphNode {name: $from}), (b:GraphNode {name: $to}) " +
            "CREATE (a)-[:CONNECTED_TO {weight: $weight}]->(b)")
    void createRelationship(String from, String to, Double weight);

    @Query("MATCH (n:GraphNode) RETURN n")
    List<GraphNode> findAllNodes();

    @Query("MATCH (a:GraphNode)-[r:CONNECTED_TO]->(b:GraphNode) RETURN a, r, b")
    List<Map<String, Object>> findAllRelationships();

}
