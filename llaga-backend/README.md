# LLaGA 后端（Spring Boot + Neo4j）

基于 Spring Boot 与 Neo4j 的图谱问答/可视化后端，提供节点管理、关系查询和 LLM 问答接口。

## 功能
- 图节点管理：新增节点、按名称查询、查看邻居节点、创建带权重关系。
- 图谱查询：一次返回所有节点与关系用于前端可视化。
- 图谱问答：解析问题中的节点名，检索图数据，拼接提示词并调用 LLM 返回答案和引用数据。
- LLM 代理：兼容 OpenAI/Text Generation WebUI/FastAPI 风格的推理接口。

## 环境依赖
- JDK 17+
- Maven（附带 `mvnw` / `mvnw.cmd`）
- Neo4j 实例（默认 `bolt://localhost:7687`，用户名/密码 `neo4j/password`）
- 可用的 LLM 服务：
  - 通过 `llm.api-url` 指向 Text Gen WebUI 的 `/v1/completions`，或
  - 本仓库的 `llm_api` 服务（FastAPI `/chat`）

## 配置
编辑 `src/main/resources/application.yml`（或用环境变量覆盖）：
```yaml
spring:
  neo4j:
    uri: bolt://localhost:7687
    authentication:
      username: neo4j
      password: password
server:
  port: 8080
llm:
  api-url: http://127.0.0.1:8000/chat   # LLM HTTP 接口
  model: vicuna-7b-v1.5
  temperature: 0.7
  max-tokens: 256
  top-p: 0.9
```

## 运行步骤
1) **启动 Neo4j**
   - 安装并启动 Neo4j Server/Desktop，端口 `7687`，账号/密码与上方配置一致（默认 `neo4j/password`）。
   - 或 Docker：`docker run -d --name llaga-neo4j -p 7474:7474 -p 7687:7687 -e NEO4J_AUTH=neo4j/password neo4j:5.21.0`
2) **启动 LLM 服务**（Text Gen WebUI 或本项目 `llm_api`，端口需与 `llm.api-url` 一致）
   - PowerShell 示例：
     ```powershell
     $env:MODEL_PATH="D:/models/vicuna-7b-v1.5"             # 必填：本地模型目录
     $env:PROJECTOR_PATH="D:/projector/.../mm_projector.bin" # 可选：需 features 前缀时使用
     uvicorn main:app --host 0.0.0.0 --port 8000            # 在 llm_api 目录下执行
     ```
3) **启动后端**
   ```bash
   ./mvnw spring-boot:run      # Windows 用 mvnw.cmd
   ```
   服务默认监听 `http://localhost:8080`，后端不提供网页根路径，访问需要走 API。

## API 速览
- 图节点/关系
  - `GET  /nodes/name/{name}`            按名称查单个节点
  - `GET  /nodes/name/all/{name}`        按名称查多个节点
  - `GET  /nodes/connected/{name}`       查询邻居节点
  - `POST /nodes/add`                    新增节点（JSON：`{name,type}`)
  - `POST /nodes/connect?from=&to=&weight=` 创建带权重关系
  - `GET  /graph/all`                    返回全部节点与关系（前端可视化）
- 问答
  - `POST /ask`                          JSON：`{"question": "Alice 和 Bob 的关系是什么？"}`
  - `POST /chat/query`                   JSON：`{"query": "...", "task": "node"}`（跨域已开启）

示例（PowerShell）：
```powershell
Invoke-RestMethod -Method Post `
  -Uri http://localhost:8080/ask `
  -ContentType 'application/json' `
  -Body '{"question":"Alice 和 Bob 的关系是什么？"}'
```

## 常见问题
- “LLM 调用失败”：检查 `llm.api-url`、模型服务是否启动、端口是否匹配，确认已设置 `MODEL_PATH`（以及可选的 `PROJECTOR_PATH`）。
- “图谱查询失败”：确认 Neo4j 服务/账号密码/库名配置正确，节点标签 `GraphNode`，关系类型 `CONNECTED_TO`，权重属性 `weight`。
