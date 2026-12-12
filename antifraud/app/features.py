"""Turns raw transfer facts into numbers a model can compare across customers."""

import math

import numpy as np

from app.schemas import TransferFeatures

FEATURE_NAMES = (
    "log_amount",
    "share_of_balance",
    "log_spike",
    "transfers_last_hour",
    "day_share",
    "new_recipient",
    "night",
    "log_account_age",
)


def vectorize(f: TransferFeatures) -> np.ndarray:
    balance = max(f.available_minor, 1)
    spike = f.amount_minor / f.average_amount_minor if f.average_amount_minor else 1.0
    return np.array(
        [
            math.log10(f.amount_minor),
            min(f.amount_minor / balance, 2.0),
            math.log10(max(spike, 0.01)),
            min(f.transfers_last_hour, 30),
            min((f.amount_day_minor + f.amount_minor) / balance, 5.0),
            float(f.new_recipient),
            float(f.hour_of_day < 6),
            math.log10(f.account_age_days + 1),
        ]
    )
