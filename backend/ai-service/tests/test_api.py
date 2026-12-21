import secrets
from uuid import uuid4
import httpx
import pytest
from fastapi.testclient import TestClient
from app.main import app


@pytest.fixture
def client(monkeypatch):
    key = secrets.token_hex(32)
    monkeypatch.setenv("INVESTIGATION_KEY", key)
    for name in ["QDRANT_URL", "REDIS_URL", "OLLAMA_MODEL"]:
        monkeypatch.delenv(name, raising=False)
    return TestClient(app, headers={"Authorization": f"Bearer {key}"})


def request(**extra):
    return dict(incident_id=str(uuid4()), service="billing", severity="HIGH", title="Failed", **extra)


def test_auth():
    assert TestClient(app).post("/api/v1/investigations", json=request()).status_code == 401


def test_redaction_and_counts(client):
    secret = secrets.token_hex()
    result = client.post("/api/v1/investigations", json=request(logs=f"Timeout {secret}\n504 timeout"))
    assert result.status_code == 200
    assert secret not in result.text
    assert result.json()["evidence"] == [{"signal": "timeout", "occurrences": 2}]


def test_no_evidence(client):
    result = client.post("/api/v1/investigations", json=request()).json()
    assert not result["hypotheses"]
    assert not result["similar"]


@pytest.mark.parametrize(("model_response", "expected_mode", "first_signal"), [
    ("connection", "local-model-assisted", "connection"),
    ("unknown-category", "local-rules", "timeout"),
])
def test_local_model_sees_only_signal_counts(client, monkeypatch, model_response, expected_mode, first_signal):
    monkeypatch.setenv("OLLAMA_MODEL", "local-model")
    private_text = secrets.token_hex()
    calls = []

    def fake_generate(url, **kwargs):
        calls.append(kwargs["json"])
        assert url == "http://127.0.0.1:11434/api/generate"
        return httpx.Response(200, json={"response": model_response}, request=httpx.Request("POST", url))

    monkeypatch.setattr("app.main.httpx.post", fake_generate)
    result = client.post("/api/v1/investigations", json=request(
        logs=f"504 timeout\n504 timeout\nconnection refused {private_text}"))

    assert result.status_code == 200
    assert result.json()["mode"] == expected_mode
    assert result.json()["evidence"][0]["signal"] == first_signal
    assert len(calls) == 1
    assert "connection refused" not in calls[0]["prompt"]
    assert private_text not in calls[0]["prompt"]
