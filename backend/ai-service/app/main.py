"""Private, local evidence analysis. Never persist or forward raw log lines."""
import hashlib
import math
import os
import re
import secrets
from collections import Counter
from functools import lru_cache
from uuid import UUID

import httpx
from fastapi import Depends, FastAPI, Header, HTTPException
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from pydantic import BaseModel, Field, SecretStr
from redis import Redis, RedisError

app = FastAPI(docs_url=None, redoc_url=None, openapi_url=None)


@app.exception_handler(RequestValidationError)
async def invalid_request(_request, _error):
    return JSONResponse(status_code=422, content={"detail": "Invalid investigation request"})


def authorize(authorization: str = Header(default="")):
    key = os.getenv("INVESTIGATION_KEY")
    if not key or not secrets.compare_digest(authorization.encode(), f"Bearer {key}".encode()):
        raise HTTPException(401, "Authentication required")


class Request(BaseModel):
    incident_id: UUID
    title: str = Field(max_length=200)
    description: str | None = Field(None, max_length=5000)
    service: str = Field(max_length=255)
    severity: str = Field(max_length=16)
    logs: SecretStr = Field(default=SecretStr(""), max_length=16000)


RULES = {
    "timeout": (r"timed? ?out|deadline exceeded|504\b", "Slow dependency or saturated request queue",
                "Compare downstream latency and queue depth at the incident time."),
    "connection": (r"connection refused|connection reset|econnrefused|unreachable",
                   "Dependency unreachable", "Check the dependency health endpoint and recent network changes."),
    "memory": (r"out of memory|outofmemory|oomkill|heap space", "Memory limit reached",
               "Check memory graphs, container limits and restart events."),
    "capacity": (r"no space left|disk full|enospc", "Storage exhaustion",
                 "Inspect free disk space and inode usage before changing retention."),
    "access": (r"unauthorized|forbidden|access denied|\b40[13]\b", "Access policy or credential mismatch",
               "Check permission changes and credential expiry without sharing secrets."),
    "server_error": (r"\b5(?:00|02|03)\b|internal server error", "Upstream application failure",
                     "Correlate traces with application errors and recent deployments."),
}


def vector(text):
    # Local feature hashing. No external inference or model download.
    values = [0.0] * 512
    for word in re.findall(r"\w+", text.casefold()):
        slot = int.from_bytes(hashlib.sha256(word.encode()).digest()[:4], "big") % len(values)
        values[slot] += 1
    norm = math.sqrt(sum(x*x for x in values)) or 1
    return [v / norm for v in values]


@lru_cache
def cache():
    return Redis.from_url(os.environ["REDIS_URL"], socket_connect_timeout=1, socket_timeout=1)


def retrieve(req, features):
    url = os.getenv("QDRANT_URL")
    if not url:
        return [], "disabled"
    name = "incident_signals"
    with httpx.Client(base_url=url, timeout=3, trust_env=False) as db:
        if db.get(f"/collections/{name}").status_code == 404:
            response = db.put(f"/collections/{name}", json={"vectors": {"size": 512, "distance": "Cosine"}})
            if response.status_code != 409:
                response.raise_for_status()
        path = f"/collections/{name}/points"
        search = {"query": features, "limit": 3, "score_threshold": 0.3,
                  "filter": {"must": [{"key": "service", "match": {"value": req.service}}],
                             "must_not": [{"has_id": [str(req.incident_id)]}]}}
        matches = db.post(path + "/query", json=search).raise_for_status().json()["result"]["points"]
        db.put(path + "?wait=true", json={"points": [{
            "id": str(req.incident_id), "vector": features,
            "payload": {"service": req.service, "severity": req.severity}
        }]}).raise_for_status()
    return [{"id": m["id"], "similarity": round(m["score"], 3)} for m in matches], "local"


def investigate(req: Request):
    counts = Counter()
    for line in [req.title, req.description or "", *req.logs.get_secret_value().splitlines()]:
        for key, (pattern, _, _) in RULES.items():
            if re.search(pattern, line, re.I):
                counts[key] += 1
    ordered = [k for k, _ in counts.most_common()]
    # Only predefined categories and counts may be sent to the optional local model.
    mode = "local-rules"
    if len(ordered) > 1 and os.getenv("OLLAMA_MODEL"):
        try:
            response = httpx.post("http://127.0.0.1:11434/api/generate", timeout=10, trust_env=False, json={
                "model": os.environ["OLLAMA_MODEL"], "stream": False,
                "prompt": f"Choose the first diagnostic category to inspect. Return one key only. {dict(counts)}",
                "options": {"temperature": 0, "num_predict": 16}
            }).raise_for_status().json()["response"].strip()
            if response in ordered:
                ordered.remove(response)
                ordered.insert(0, response)
                mode = "local-model-assisted"
        except (httpx.HTTPError, KeyError, ValueError):
            pass
    features = vector(req.title + " " + " ".join(ordered))
    try:
        matches, retrieval = retrieve(req, features)
    except (httpx.HTTPError, KeyError, ValueError):
        matches, retrieval = [], "unavailable"
    return {"mode": mode, "retrieval": retrieval, "similar": matches,
            "evidence": [{"signal": k, "occurrences": counts[k]} for k in ordered],
            "hypotheses": [RULES[k][1] for k in ordered],
            "actions": [RULES[k][2] for k in ordered] or ["Collect timestamps, traces and recent changes."],
            "uncertainty": "Unconfirmed hypotheses. Verify against telemetry." if ordered
                           else "No recognized indicators. Cause unknown."}


@app.get("/health")
def health():
    return {"status": "ok"}


@app.post("/api/v1/investigations", dependencies=[Depends(authorize)])
def analyze(req: Request):
    if os.getenv("REDIS_URL"):
        try:
            key = f"analysis-rate:{req.incident_id}"
            calls, _ = cache().pipeline().incr(key).expire(key, 60, nx=True).execute()
            if calls > 12:
                raise HTTPException(429, "Investigation rate exceeded")
        except RedisError as exc:
            raise HTTPException(503, "Rate limiter unavailable") from exc
    return investigate(req)
