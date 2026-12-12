"""
A gradient boosting model trained on synthetic transfers.

There is no real fraud data in a pet project, so the training set is generated from two hand-made
distributions: ordinary payments and typical takeover fraud (a large share of the balance, a new
recipient, bursts of transfers, night time, a fresh account). The point is the pipeline — features,
training, versioning, explainable output — not the numbers themselves.
"""

from dataclasses import dataclass

import numpy as np
from sklearn.ensemble import HistGradientBoostingClassifier
from sklearn.metrics import roc_auc_score
from sklearn.model_selection import train_test_split

from app.features import vectorize
from app.schemas import TransferFeatures

FRAUD_SHARE = 0.05


def _transfer(rng: np.random.Generator, fraud: bool) -> TransferFeatures:
    average = float(rng.lognormal(np.log(300_000), 1.0))
    if fraud:
        amount = average * rng.lognormal(1.8, 0.7)
        available = amount * rng.uniform(0.95, 1.6)
        age = int(rng.exponential(5)) if rng.random() < 0.4 else int(rng.exponential(500)) + 7
        velocity = int(rng.poisson(3))
        day = amount * rng.poisson(2)
        new_recipient = rng.random() < 0.9
        hour = int(rng.integers(0, 6)) if rng.random() < 0.4 else int(rng.integers(0, 24))
    else:
        amount = average * rng.lognormal(0, 0.6)
        available = amount * rng.uniform(2, 40)
        age = int(rng.exponential(600)) + 7
        velocity = int(rng.poisson(0.4))
        day = amount * rng.poisson(1)
        new_recipient = rng.random() < 0.3
        hour = int(np.clip(rng.normal(14, 4), 0, 23))
    return TransferFeatures(
        amount_minor=max(int(amount), 100),
        available_minor=int(available),
        account_age_days=age,
        transfers_last_hour=velocity,
        amount_day_minor=int(day),
        average_amount_minor=average,
        new_recipient=new_recipient,
        hour_of_day=hour,
    )


def synthetic_dataset(samples: int, seed: int) -> tuple[np.ndarray, np.ndarray]:
    rng = np.random.default_rng(seed)
    labels = rng.random(samples) < FRAUD_SHARE
    x = np.stack([vectorize(_transfer(rng, bool(is_fraud))) for is_fraud in labels])
    return x, labels.astype(int)


@dataclass(frozen=True)
class FraudModel:
    classifier: HistGradientBoostingClassifier
    version: str
    holdout_auc: float

    def probability(self, features: TransferFeatures) -> float:
        return float(self.classifier.predict_proba(vectorize(features).reshape(1, -1))[0, 1])


def train(samples: int, seed: int) -> FraudModel:
    x, y = synthetic_dataset(samples, seed)
    x_train, x_test, y_train, y_test = train_test_split(x, y, test_size=0.2, stratify=y, random_state=seed)
    classifier = HistGradientBoostingClassifier(max_iter=200, learning_rate=0.08, random_state=seed)
    classifier.fit(x_train, y_train)
    auc = float(roc_auc_score(y_test, classifier.predict_proba(x_test)[:, 1]))
    return FraudModel(classifier, version=f"hgb-synthetic-{seed}-{samples}", holdout_auc=auc)
