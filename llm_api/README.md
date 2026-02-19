# LLaGA LLM 服务（FastAPI）

本服务将本地 HuggingFace 模型暴露为 `/chat` 接口，兼容后端调用，支持可选的特征投影（节点/边向量前缀）。

## 功能
- 载入本地离线模型（需设置 `MODEL_PATH`）。
- `/chat`：接受提示词，返回模型生成的 `answer`。
- 可选 `features` 前缀：结合任务类型（节点/链路）注入投影后的向量。
- `/health`：健康检查。

## 环境依赖
- Python 3.10+
- PyTorch（`pip install torch`，或安装 CUDA 版本）
- 其他依赖：
  ```bash
  pip install -r requirements.txt
  ```

## 必需/可选环境变量
- `MODEL_PATH` **必需**：本地模型目录（含 tokenizer、权重）。示例：`D:/models/vicuna-7b-v1.5`
- `OFFLOAD_FOLDER` 可选：CUDA 模式下的权重卸载目录，默认 `<MODEL_PATH>/offload`
- `PROJECTOR_PATH` 可选：投影器权重，默认尝试 `adapter_model.bin` / `mm_projector.bin` / `adapter_projector.bin`
- `PROJECTOR_IN_DIM` / `PROJECTOR_OUT_DIM` 可选：手动指定投影器输入/输出维度

## 运行
```bash
set MODEL_PATH=D:/models/vicuna-7b-v1.5               # PowerShell 用 $env:MODEL_PATH=
# 显存不足时可强制 CPU： set LLAGA_DEVICE=cpu
# 如需 features 前缀（可选）
set PROJECTOR_PATH=D:/projector/.../mm_projector.bin
uvicorn main:app --host 0.0.0.0 --port 8000
```
启动后：
- 健康检查：`curl http://localhost:8000/health`
- 聊天接口：`POST http://localhost:8000/chat`

## 请求示例
```bash
curl -X POST http://localhost:8000/chat \
  -H "Content-Type: application/json" \
  -d '{
    "prompt": "介绍一下 LLaGA 项目",
    "max_tokens": 128,
    "temperature": 0.7,
    "top_p": 0.9,
    "task": "node"
  }'
```

### 向量前缀示例（节点/链路任务）
`features` 为二维数组：  
- 节点任务（task=node/nd）：1 组向量  
- 链路任务（task=link/lp/link_prediction）：2 组向量  
投影器输入维度默认从 `config.json.mm_hidden_size` 或权重推断，需与模型匹配。
```bash
curl -X POST http://localhost:8000/chat \
  -H "Content-Type: application/json" \
  -d '{
    "prompt": "预测节点 A 与 B 的关系",
    "max_tokens": 64,
    "task": "link",
    "features": [
      [0.1, 0.2, ...],   # 源节点向量
      [0.3, 0.4, ...]    # 目标节点向量
    ]
  }'
```

## 调优建议
- CPU 运行较慢，可在有 CUDA 的机器上运行；`torch_dtype` 会自动切换为 `float16`。
- 大模型占用显存较高，可设置 `OFFLOAD_FOLDER` 以分层卸载。
- 如未找到投影器且传入了 `features`，接口会返回 400，请确认 `PROJECTOR_PATH` 或权重文件存在。
