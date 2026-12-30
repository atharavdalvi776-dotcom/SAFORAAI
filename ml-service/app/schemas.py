from typing import Literal
from pydantic import BaseModel, Field


class RouteRiskFeatures(BaseModel):
    city_code: str = Field(default="pune", min_length=1, max_length=50)
    distance_meters: float = Field(..., gt=0)
    duration_seconds: float = Field(..., gt=0)
    streetlight_count: int = Field(..., ge=0)
    road_segment_count: int = Field(..., ge=0)
    primary_road_ratio: float = Field(default=0.0, ge=0.0, le=1.0)
    hour_of_day: int | None = Field(default=None, ge=0, le=23)


class RiskPredictionResponse(BaseModel):
    prediction_available: bool
    status: Literal["PREDICTED", "MODEL_NOT_TRAINED"]
    risk_score: float | None = Field(default=None, ge=0.0, le=100.0)
    safety_contribution_score: int | None = Field(default=None, ge=0, le=100)
    model_version: str
    note: str


class TrainingSample(BaseModel):
    distance_meters: float = Field(..., gt=0)
    duration_seconds: float = Field(..., gt=0)
    streetlight_count: int = Field(..., ge=0)
    road_segment_count: int = Field(..., ge=0)
    primary_road_ratio: float = Field(..., ge=0.0, le=1.0)
    high_risk_label: int = Field(..., ge=0, le=1)


class TrainingRequest(BaseModel):
    model_version: str = Field(..., min_length=1, max_length=50)
    samples: list[TrainingSample] = Field(..., min_length=10)


class TrainingEvaluationResponse(BaseModel):
    model_version: str
    sample_count: int
    accuracy: float
    roc_auc: float | None
    artifact_path: str
