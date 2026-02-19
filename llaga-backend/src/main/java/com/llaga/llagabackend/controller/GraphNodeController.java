package com.llaga.llagabackend.controller;

import com.llaga.llagabackend.model.GraphNode;
import com.llaga.llagabackend.repository.GraphNodeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController   // 表示这是一个REST接口控制器
@RequestMapping("/nodes")  // 统一接口路径前缀，例如 http://localhost:8080/nodes
public class GraphNodeController {

    @Autowired
    private GraphNodeRepository graphNodeRepository;

    // 根据名称查询单个节点
    @GetMapping("/name/{name}")
    public GraphNode getNodeByName(@PathVariable String name) {
        return graphNodeRepository.findByName(name);
    }

    // 查询所有名称匹配的节点（可能多个）
    @GetMapping("/name/all/{name}")
    public List<GraphNode> getAllNodesByName(@PathVariable String name) {
        return graphNodeRepository.findAllByName(name);

    }

    // 查询与某个节点连接的所有节点
    @GetMapping("/connected/{name}")
    public List<GraphNode> getConnectedNodes(@PathVariable String name) {
        return graphNodeRepository.findConnectedNodes(name);
    }

    // 保存一个节点（POST 请求）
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
