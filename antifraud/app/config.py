from functools import lru_cache

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """Scoring settings, overridable with ANTIFRAUD_* environment variables."""

    model_config = SettingsConfigDict(env_prefix="ANTIFRAUD_")

    # Share of the final score that comes from the model; the rest comes from the rules.
    model_weight: float = 0.5
    training_samples: int = 20_000
    random_state: int = 7
    large_amount_minor: int = 5_000_000


@lru_cache
def get_settings() -> Settings:
    return Settings()
