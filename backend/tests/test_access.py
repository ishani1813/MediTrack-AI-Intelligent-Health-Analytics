"""Pure logic tests for per-patient authorization (no database or HTTP needed)."""
from app.core.access import can_access_patient, is_owner


def test_staff_can_access_any_patient():
    for role in ("admin", "doctor"):
        user = {"sub": "1", "role": role}
        assert can_access_patient(user, None)
        assert can_access_patient(user, 99)


def test_patient_can_only_access_their_own_record():
    user = {"sub": "7", "role": "patient"}
    assert can_access_patient(user, 7)
    assert not can_access_patient(user, 8)


def test_patient_cannot_access_unlinked_patient_rows():
    assert not can_access_patient({"sub": "7", "role": "patient"}, None)


def test_unknown_role_or_malformed_token_is_denied():
    assert not can_access_patient({"sub": "7", "role": "visitor"}, 7)
    assert not can_access_patient({"role": "patient"}, 7)
    assert not is_owner({"sub": "not-a-number", "role": "patient"}, 7)
