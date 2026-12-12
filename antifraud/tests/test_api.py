from fastapi.testclient import TestClient

from app.main import create_app


def client() -> TestClient:
    return TestClient(create_app())


def test_health_reports_the_model():
    with client() as c:
        body = c.get("/health").json()
    assert body["status"] == "ok"
    assert body["model"].startswith("hgb-synthetic")


def test_scores_a_transfer(ordinary, takeover):
    with client() as c:
        calm = c.post("/api/v1/score", json=ordinary.model_dump()).json()
        risky = c.post("/api/v1/score", json=takeover.model_dump()).json()
    assert calm["score"] < 0.3
    assert risky["score"] > 0.9
    assert risky["reasons"]


def test_rejects_invalid_input(ordinary):
    bad = ordinary.model_dump() | {"amount_minor": 0, "hour_of_day": 25}
    with client() as c:
        response = c.post("/api/v1/score", json=bad)
    assert response.status_code == 422
