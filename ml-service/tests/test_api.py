from pathlib import Path
from fastapi.testclient import TestClient

from app.main import app, model_service
from app.pipeline import RiskModelService
from app.schemas import TrainingSample

client = TestClient(app)


def test_health_reports_untrained_by_default(tmp_path: Path):
    model_service.model_path = tmp_path / "missing.joblib"
    model_service.pipeline = None
    model_service.model_version = "untrained-baseline"

    res = client.get("/health")
    assert res.status_code == 200
    body = res.json()
    assert body["status"] == "running"
    assert body["model_trained"] is False


def test_predict_risk_returns_unavailable_when_untrained(tmp_path: Path):
    model_service.model_path = tmp_path / "missing.joblib"
    model_service.pipeline = None
    model_service.model_version = "untrained-baseline"

    res = client.post(
        "/predict-risk",
        json={
            "city_code": "pune",
            "distance_meters": 1200.0,
            "duration_seconds": 900.0,
            "streetlight_count": 10,
            "road_segment_count": 4,
            "primary_road_ratio": 0.5,
        },
    )
    assert res.status_code == 200
    body = res.json()
    assert body["prediction_available"] is False
    assert body["status"] == "MODEL_NOT_TRAINED"
    assert body["risk_score"] is None
    assert body["safety_contribution_score"] is None


def test_predict_risk_validates_inputs():
    res = client.post(
        "/predict-risk",
        json={
            "distance_meters": -10,
            "duration_seconds": 100,
            "streetlight_count": 0,
            "road_segment_count": 0,
        },
    )
    assert res.status_code == 422


def test_training_and_inference_pipeline(tmp_path: Path):
    svc = RiskModelService(model_path=tmp_path / "test_model.joblib")
    samples = [
        TrainingSample(
            distance_meters=1000.0 + i * 50,
            duration_seconds=800.0,
            streetlight_count=25 if i % 2 == 0 else 1,
            road_segment_count=5,
            primary_road_ratio=0.8 if i % 2 == 0 else 0.1,
            high_risk_label=0 if i % 2 == 0 else 1,
        )
        for i in range(16)
    ]

    eval_result = svc.train_and_evaluate("v1.0.0-test", samples)
    assert eval_result["sample_count"] == 16
    assert 0.0 <= eval_result["accuracy"] <= 1.0
    assert svc.is_trained()

    model_service.pipeline = svc.pipeline
    model_service.model_version = svc.model_version
    res = client.post(
        "/predict-risk",
        json={
            "distance_meters": 1000.0,
            "duration_seconds": 800.0,
            "streetlight_count": 20,
            "road_segment_count": 5,
            "primary_road_ratio": 0.7,
        },
    )
    assert res.status_code == 200
    body = res.json()
    assert body["prediction_available"] is True
    assert body["status"] == "PREDICTED"
    assert 0 <= body["safety_contribution_score"] <= 100
