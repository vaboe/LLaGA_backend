import os
import json
from functools import lru_cache
from typing import List, Optional

import torch
import torch.nn as nn
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel
from transformers import AutoModelForCausalLM, AutoTokenizer


class ChatRequest(BaseModel):
    prompt: str
    max_tokens: int = 128
    temperature: float = 0.7
    top_p: float = 0.9
    features: Optional[List[List[float]]] = None  # 投影器输入，每个虚拟 token 一行
    task: Optional[str] = "node"  # node/nd -> 1 个特征；link/lp -> 2 个特征


class ChatResponse(BaseModel):
    answer: str


@lru_cache()
def load_tokenizer_and_model():
    model_path = os.environ.get("MODEL_PATH")
    if not model_path:
        raise ValueError("环境变量 MODEL_PATH 未设置，例如 $env:MODEL_PATH=\"D:/models/vicuna-7b-v1.5\"")
    model_path = model_path.replace("\\", "/")
    if not os.path.isdir(model_path):
        raise ValueError(f"MODEL_PATH 目录不存在: {model_path}")

    # 允许通过 LLAGA_DEVICE=cpu 强制走 CPU，显存不足时可回退
    device_preference = os.environ.get("LLAGA_DEVICE") or ("cuda" if torch.cuda.is_available() else "cpu")
    device_preference = device_preference.lower()

    def load_on(device: str):
        torch_dtype = torch.float16 if device == "cuda" else torch.float32
        offload_folder = os.environ.get("OFFLOAD_FOLDER") or os.path.join(model_path, "offload")
        os.makedirs(offload_folder, exist_ok=True)
        tokenizer = AutoTokenizer.from_pretrained(model_path, local_files_only=True, use_fast=False)
        model = AutoModelForCausalLM.from_pretrained(
            model_path,
            torch_dtype=torch_dtype,
            device_map=None if device == "cuda" else "cpu",
            local_files_only=True,
            offload_folder=offload_folder if device == "cuda" else None,
            low_cpu_mem_usage=False,
        )
        model.to(device)
        model.eval()
        projector = load_projector(model_path, model, device, torch_dtype)
        return tokenizer, model, projector, device

    if device_preference == "cuda":
        try:
            return load_on("cuda")
        except RuntimeError as e:
            if "out of memory" in str(e).lower():
                torch.cuda.empty_cache()
                print("[LLAGA] CUDA 显存不足，回退到 CPU 加载。")
                return load_on("cpu")
            raise
    else:
        return load_on("cpu")


def load_projector(model_path: str, model, device: str, torch_dtype):
    # 默认维度，支持 config/env/权重推断覆盖
    in_dim = 2543
    out_dim = 4096
    # config.json
    cfg_path = os.path.join(model_path, "config.json")
    if os.path.isfile(cfg_path):
        try:
            with open(cfg_path, "r", encoding="utf-8") as f:
                cfg = json.load(f)
            in_dim = cfg.get("mm_hidden_size", in_dim)
            out_dim = cfg.get("hidden_size", out_dim)
        except Exception:
            pass
    # env 覆盖
    env_in = os.environ.get("PROJECTOR_IN_DIM")
    if env_in:
        try:
            in_dim = int(env_in)
        except Exception:
            pass
    env_out = os.environ.get("PROJECTOR_OUT_DIM")
    if env_out:
        try:
            out_dim = int(env_out)
        except Exception:
            pass
    # 模型 config 覆盖
    if getattr(model, "config", None) and getattr(model.config, "hidden_size", None):
        out_dim = model.config.hidden_size

    # 查找权重
    proj_path_env = os.environ.get("PROJECTOR_PATH")
    candidates = [
        proj_path_env,
        os.path.join(model_path, "adapter_model.bin"),
        os.path.join(model_path, "mm_projector.bin"),
        os.path.join(model_path, "adapter_projector.bin"),
    ]
    proj_path = next((p for p in candidates if p and os.path.isfile(p)), None)
    if not proj_path:
        return None

    state = torch.load(proj_path, map_location=device)
    w_key = next((k for k in ["model.mm_projector.weight", "mm_projector.weight", "projector.weight"] if k in state), None)
    b_key = next((k for k in ["model.mm_projector.bias", "mm_projector.bias", "projector.bias"] if k in state), None)
    if w_key is None or b_key is None:
        raise ValueError("投影器权重中未找到 weight/bias 键")
    # 若未得维度，使用权重形状
    in_dim = state[w_key].shape[1] if in_dim is None else in_dim
    out_dim = state[w_key].shape[0] if out_dim is None else out_dim

    projector = nn.Linear(in_dim, out_dim, bias=True, device=device, dtype=torch_dtype)
    projector.weight.data.copy_(state[w_key].to(device=device, dtype=torch_dtype))
    projector.bias.data.copy_(state[b_key].to(device=device, dtype=torch_dtype))
    projector.eval()
    return projector


app = FastAPI(title="LLaGA LLM API", version="0.1.0")


@app.get("/health")
def health():
    return {"status": "ok"}


@app.post("/chat", response_model=ChatResponse)
def chat(req: ChatRequest):
    try:
        tokenizer, model, projector, device = load_tokenizer_and_model()
    except ValueError as e:
        # 常见于 MODEL_PATH/PROJECTOR_PATH 未设置或路径不存在
        raise HTTPException(status_code=400, detail=str(e))
    except Exception as e:
        raise HTTPException(status_code=500, detail=f"模型加载失败: {e}")

    inputs = tokenizer(req.prompt, return_tensors="pt", padding=False, add_special_tokens=True)
    if device == "cuda":
        inputs = {k: v.to(device) for k, v in inputs.items()}
    base_dtype = model.get_input_embeddings().weight.dtype

    if req.features:
        if projector is None:
            raise HTTPException(status_code=400, detail="未找到 projector 权重或 mm_hidden_size，无法使用 features")
        projector = projector.to(device=device, dtype=base_dtype)
        task = (req.task or "node").lower()
        prefix_tokens = 2 if task in ["link", "lp", "link_prediction", "link-prediction"] else 1
        if len(req.features) != prefix_tokens:
            raise HTTPException(status_code=400, detail=f"features 数量应为 {prefix_tokens} 个，当前 {len(req.features)}")
        feat = torch.tensor(req.features, dtype=base_dtype, device=device)
        expected_in = projector.weight.shape[1]
        if feat.shape[1] != expected_in:
            raise HTTPException(status_code=400, detail=f"feature 维度应为 {expected_in}，当前 {feat.shape[1]}")
        with torch.no_grad():
            proj_embeds = projector(feat).unsqueeze(0)  # (1, T, hidden)
            text_embeds = model.get_input_embeddings()(inputs["input_ids"])
            inputs_embeds = torch.cat([proj_embeds, text_embeds], dim=1)
            attn_mask = torch.cat(
                [
                    torch.ones((1, prefix_tokens), dtype=inputs["attention_mask"].dtype, device=device),
                    inputs["attention_mask"],
                ],
                dim=1,
            )
            output_ids = model.generate(
                inputs_embeds=inputs_embeds,
                attention_mask=attn_mask,
                max_new_tokens=req.max_tokens,
                temperature=req.temperature,
                top_p=req.top_p,
                do_sample=True,
                pad_token_id=tokenizer.eos_token_id,
            )
    else:
        with torch.no_grad():
            output_ids = model.generate(
                **inputs,
                max_new_tokens=req.max_tokens,
                temperature=req.temperature,
                top_p=req.top_p,
                do_sample=True,
                pad_token_id=tokenizer.eos_token_id,
            )

    answer = tokenizer.decode(output_ids[0][inputs["input_ids"].shape[-1]:], skip_special_tokens=True)
    return ChatResponse(answer=answer.strip())


# 运行： uvicorn llm_api.main:app --host 0.0.0.0 --port 8000
