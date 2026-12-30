# SaforaAI ML Risk Service

FastAPI + Scikit-learn microservice for route crime-risk inference and model evaluation.

## Endpoints
- `GET /health` — Service and model readiness status.
- `POST /predict-risk` — Returns risk inference when a verified model is trained, or `MODEL_NOT_TRAINED` (`prediction_available: false`) when no verified model exists.
- `POST /train` — Trains and evaluates a `StandardScaler` + `RandomForestClassifier` pipeline on labeled datasets and persists the versioned artifact.

## Local Run & Tests
```bash
cd ml-service
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
pytest
uvicorn app.main:app --reload --port 8000
```
