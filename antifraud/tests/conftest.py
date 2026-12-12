import pytest

from app.schemas import TransferFeatures


@pytest.fixture
def ordinary() -> TransferFeatures:
    """A usual afternoon payment to a known person, a small part of the balance."""
    return TransferFeatures(
        amount_minor=250_000,
        available_minor=8_000_000,
        account_age_days=900,
        transfers_last_hour=0,
        amount_day_minor=0,
        average_amount_minor=300_000,
        new_recipient=False,
        hour_of_day=14,
    )


@pytest.fixture
def takeover() -> TransferFeatures:
    """Looks like a stolen account: everything to a new person at night, after several quick transfers."""
    return TransferFeatures(
        amount_minor=7_800_000,
        available_minor=8_000_000,
        account_age_days=3,
        transfers_last_hour=6,
        amount_day_minor=1_000_000,
        average_amount_minor=300_000,
        new_recipient=True,
        hour_of_day=3,
    )
