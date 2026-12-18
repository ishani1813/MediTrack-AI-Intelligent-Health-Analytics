"""
Per-patient authorization.

Role checks (require_doctor_or_admin, ...) say WHICH KIND of user may call an endpoint. They do not stop a
logged-in user from asking for somebody else's data by changing the id in the URL (an IDOR). This module adds
that second check: staff (admin, doctor) may access any patient, a 'patient' user only their own record.

A patient row belongs to a user when patients.user_id equals the user id in the JWT ("sub").
"""
from fastapi import HTTPException, status
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.models.models import Patient

STAFF_ROLES = ("admin", "doctor")


def is_owner(current_user: dict, patient_user_id: int | None) -> bool:
    if patient_user_id is None:
        return False
    try:
        return int(current_user.get("sub")) == patient_user_id
    except (TypeError, ValueError):
        return False


def can_access_patient(current_user: dict, patient_user_id: int | None) -> bool:
    role = current_user.get("role")
    if role in STAFF_ROLES:
        return True
    if role == "patient":
        return is_owner(current_user, patient_user_id)
    return False


async def require_patient_access(db: AsyncSession, current_user: dict, patient_id: int) -> None:
    """Raise 403 unless the caller may access this patient. Staff skip the database lookup."""
    if current_user.get("role") in STAFF_ROLES:
        return
    owner_id = await db.scalar(select(Patient.user_id).where(Patient.id == patient_id))
    if not can_access_patient(current_user, owner_id):
        # Same answer whether the patient exists or not, so ids cannot be probed.
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Not allowed to access this patient")
