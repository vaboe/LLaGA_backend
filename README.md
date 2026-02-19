# LLaGA_backend 使用说明

本仓库包含：
- `llm_api/`：FastAPI 模型推理服务（/chat），需本地模型与投影器权重。
- `llaga-backend/`：Spring Boot 后端，连接 Neo4j，并转发请求到 LLM。
- `scripts/`：便捷脚本（Neo4j 安装/启动、后端一键启动）。

## 一键启动（推荐）
在服务器当前目录（`/root/autodl-tmp/LLaGA_backend`）：
```bash
# 仅首次：赋予执行权限
chmod +x scripts/*.sh

# 启动 LLM + 后端（需要模型/投影器已在指定路径）
./scripts/start_llaga_stack.sh
```
默认端口：LLM 8000，后端 8080。模型/投影器路径已写死：
- MODEL_PATH=/root/autodl-tmp/models/vicuna-7b-v1.5
- PROJECTOR_PATH=/root/autodl-tmp/LLaGA-master/checkpoints/cora.3/llaga-vicuna-7b-simteg-2-10-linear-projector_nc-lp-nd/mm_projector.bin

日志：`llm_api.log`、`spring_backend.log`。

## 手动启动
### 1) LLM 服务（llm_api）
```bash
cd /root/autodl-tmp/LLaGA_backend/llm_api
python3 -m venv .venv
source .venv/bin/activate
pip install --upgrade pip
pip install -r requirements.txt

export MODEL_PATH="/root/autodl-tmp/models/vicuna-7b-v1.5"
export PROJECTOR_PATH="/root/autodl-tmp/LLaGA-master/checkpoints/cora.3/llaga-vicuna-7b-simteg-2-10-linear-projector_nc-lp-nd/mm_projector.bin"
export LLAGA_DEVICE="cuda"                 # 显存不足可设 cpu
export OFFLOAD_FOLDER="${MODEL_PATH}/offload"

uvicorn main:app --host 0.0.0.0 --port 8000
# 健康检查
curl http://127.0.0.1:8000/health
```

### 2) Neo4j
已安装的情况下直接启动并设置密码：
```bash
neo4j-admin dbms set-initial-password 'password'   # 仅首次
neo4j console                                      # 前台运行，需后台可用 nohup/tmux
cypher-shell -a bolt://localhost:7687 -u neo4j -p password "RETURN 1"
```
若需要安装，可参考 `scripts/neo4j_setup.sh`（无 sudo 时请去掉脚本里的 sudo）。

### 3) 后端（llaga-backend）
```bash
cd /root/autodl-tmp/LLaGA_backend/llaga-backend
chmod +x mvnw
./mvnw spring-boot:run \
  -Dspring-boot.run.arguments="--server.port=8080 --llm.api-url=http://127.0.0.1:8000/chat"
```
如果 Neo4j 主机/端口/密码不同，请修改 `src/main/resources/application.yml` 或通过启动参数覆盖：
`--spring.neo4j.uri=bolt://HOST:7687 --spring.neo4j.authentication.password=XXXX`

## 接口验证
- LLM：`curl http://127.0.0.1:8000/health`
- 后端：`curl -X POST http://127.0.0.1:8080/chat/query -H "Content-Type: application/json" -d '{"query":"ping"}'`

## 常见问题
- 缺少 protobuf：`pip install --upgrade protobuf`（在当前 venv）。
- /chat/query 404：请求打到 8000 了，请确保前端指向 8080（Spring 后端）。
- CORS/跨域：后端已 `@CrossOrigin("*")`，若浏览器仍报错，检查端口是否通、是否走了错误的主机或被代理拦截。
