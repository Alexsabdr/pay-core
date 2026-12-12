from pydantic import BaseModel, Field


class TransferFeatures(BaseModel):
    """What paycore knows about a transfer at the moment of scoring. Amounts are in kopecks."""

    amount_minor: int = Field(gt=0)
    available_minor: int = Field(ge=0)
    account_age_days: int = Field(ge=0)
    transfers_last_hour: int = Field(ge=0)
    amount_day_minor: int = Field(ge=0)
    average_amount_minor: float = Field(ge=0)
    new_recipient: bool
    hour_of_day: int = Field(ge=0, le=23)


class ScoreResponse(BaseModel):
    score: float = Field(ge=0, le=1)
    reasons: list[str]
    rules_score: float
    model_score: float
    model_version: str
