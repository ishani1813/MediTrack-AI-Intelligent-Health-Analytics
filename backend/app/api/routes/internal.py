"""
Service-to-service endpoints for the Spring Boot API.

Spring owns auth, the database, and caching. This service only runs the models:
no DB access, no JWT. Callers must send the shared secret in X-Internal-Key.
Never publish these routes to the internet; keep them on the private Docker network.
"""
import secrets
from typing import Any

from fastapi import APIRouter, Depends, Header, HTTPException, status
from pydantic import BaseModel, Field

from app.core.config import settings
from app.services.ml.predictor import ml_service
from app.services.rag.triage import rag_service

router = APIRouter(prefix="/internal", tags=["Internal (service-to-service)"])


async def require_internal_key(x_internal_key: str | None = Header(default=None)) -> None:
    expected = settings.INTERNAL_API_KEY
    # Fail closed: if the key is not configured, nobody gets in.
    if not expected or not x_internal_key or not secrets.compare_digest(x_internal_key, expected):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Invalid internal API key")


class InternalPredictRequest(BaseModel):
    features: dict[str, Any]


class InternalTriageRequest(BaseModel):
    symptoms: str = Field(..., min_length=5, max_length=2000)
    patient_age: int | None = None
    patient_gender: str | None = None
    medical_history: list[str] | None = []


@router.post("/predict", dependencies=[Depends(require_internal_key)])
async def internal_predict(payload: InternalPredictRequest) -> dict[str, Any]:
    return await ml_service.predict(payload.features)


@router.post("/triage", dependencies=[Depends(require_internal_key)])
async def internal_triage(payload: InternalTriageRequest) -> dict[str, Any]:
    return await rag_service.triage(
        symptoms=payload.symptoms,
        patient_age=payload.patient_age,
        patient_gender=payload.patient_gender,
        medical_history=payload.medical_history,
    )
