from fastapi import FastAPI

from app.pipeline import RiskModelService
from app.schemas import (
    RiskPredictionResponse,
    RouteRiskFeatures,
    TrainingEvaluationResponse,
    TrainingRequest,
)

app = FastAPI(
    title="SaforaAI ML Risk Service",
    version="0.1.0",
    description="Risk prediction and evaluation microservice for SaforaAI.",
)

model_service = RiskModelService()


@app.get("/health")
def health() -> dict:
    return {
        "service": "safora-ml-service",
        "status": "running",
        "model_trained": model_service.is_trained(),
        "model_version": model_service.model_version,
    }


@app.post("/predict-risk", response_model=RiskPredictionResponse)
def predict_risk(features: RouteRiskFeatures) -> RiskPredictionResponse:
    available, risk_score, safety_score, version, note = model_service.predict(features)
    return RiskPredictionResponse(
        prediction_available=available,
        status="PREDICTED" if available else "MODEL_NOT_TRAINED",
        risk_score=risk_score,
        safety_contribution_score=safety_score,
        model_version=version,
        note=note,
    )


@app.post("/train", response_model=TrainingEvaluationResponse)
def train_model(request: TrainingRequest) -> TrainingEvaluationResponse:
    result = model_service.train_and_evaluate(request.model_version, request.samples)
    return TrainingEvaluationResponse(**result)
