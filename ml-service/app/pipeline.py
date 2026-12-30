from pathlib import Path
import joblib
import numpy as np
from sklearn.ensemble import RandomForestClassifier
from sklearn.metrics import accuracy_score, roc_auc_score
from sklearn.model_selection import train_test_split
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import StandardScaler

from app.schemas import RouteRiskFeatures, TrainingSample

DEFAULT_MODEL_PATH = Path(__file__).resolve().parent.parent / "models" / "risk_model.joblib"


def extract_feature_vector(
    distance_meters: float,
    duration_seconds: float,
    streetlight_count: int,
    road_segment_count: int,
    primary_road_ratio: float,
) -> list[float]:
    distance_km = max(distance_meters / 1000.0, 0.05)
    streetlights_per_km = streetlight_count / distance_km
    segments_per_km = road_segment_count / distance_km
    avg_speed_mps = distance_meters / max(duration_seconds, 1.0)
    return [
        distance_km,
        streetlights_per_km,
        segments_per_km,
        primary_road_ratio,
        avg_speed_mps,
    ]


class RiskModelService:
    def __init__(self, model_path: Path = DEFAULT_MODEL_PATH):
        self.model_path = model_path
        self.pipeline: Pipeline | None = None
        self.model_version: str = "untrained-baseline"
        self._load_if_exists()

    def _load_if_exists(self) -> None:
        if self.model_path.exists():
            bundle = joblib.load(self.model_path)
            self.pipeline = bundle["pipeline"]
            self.model_version = bundle["model_version"]

    def is_trained(self) -> bool:
        return self.pipeline is not None

    def predict(self, features: RouteRiskFeatures) -> tuple[bool, float | None, int | None, str, str]:
        if self.pipeline is None:
            return (
                False,
                None,
                None,
                "untrained-baseline",
                "No verified crime-risk model has been trained yet; returning unavailable state.",
            )

        vector = np.array([
            extract_feature_vector(
                features.distance_meters,
                features.duration_seconds,
                features.streetlight_count,
                features.road_segment_count,
                features.primary_road_ratio,
            )
        ])
        probs = self.pipeline.predict_proba(vector)[0]
        high_risk_prob = float(probs[1]) if len(probs) > 1 else float(probs[0])
        risk_score = round(high_risk_prob * 100.0, 2)
        safety_contribution = max(0, min(100, round((1.0 - high_risk_prob) * 100.0)))
        return (
            True,
            risk_score,
            safety_contribution,
            self.model_version,
            f"ML risk inference completed (estimated risk index: {risk_score}/100).",
        )

    def train_and_evaluate(self, model_version: str, samples: list[TrainingSample]) -> dict:
        x = np.array([
            extract_feature_vector(
                s.distance_meters,
                s.duration_seconds,
                s.streetlight_count,
                s.road_segment_count,
                s.primary_road_ratio,
            )
            for s in samples
        ])
        y = np.array([s.high_risk_label for s in samples])

        stratify_arg = y if len(np.unique(y)) > 1 and min(np.bincount(y)) >= 2 else None
        x_train, x_test, y_train, y_test = train_test_split(
            x, y, test_size=0.25, random_state=42, stratify=stratify_arg
        )

        pipeline = Pipeline([
            ("scaler", StandardScaler()),
            ("classifier", RandomForestClassifier(n_estimators=50, random_state=42)),
        ])
        pipeline.fit(x_train, y_train)

        y_pred = pipeline.predict(x_test)
        acc = float(accuracy_score(y_test, y_pred))
        roc_auc: float | None = None
        if len(np.unique(y_test)) > 1:
            y_prob = pipeline.predict_proba(x_test)[:, 1]
            roc_auc = float(roc_auc_score(y_test, y_prob))

        self.model_path.parent.mkdir(parents=True, exist_ok=True)
        joblib.dump({"pipeline": pipeline, "model_version": model_version}, self.model_path)
        self.pipeline = pipeline
        self.model_version = model_version

        return {
            "model_version": model_version,
            "sample_count": len(samples),
            "accuracy": round(acc, 4),
            "roc_auc": round(roc_auc, 4) if roc_auc is not None else None,
            "artifact_path": str(self.model_path),
        }
