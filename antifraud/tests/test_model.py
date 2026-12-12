import numpy as np
import pytest

from app.features import FEATURE_NAMES, vectorize
from app.model import FRAUD_SHARE, synthetic_dataset, train


@pytest.fixture(scope="module")
def model():
    return train(samples=6_000, seed=3)


def test_vector_has_a_value_per_feature(ordinary):
    vector = vectorize(ordinary)
    assert vector.shape == (len(FEATURE_NAMES),)
    assert np.isfinite(vector).all()


def test_dataset_is_reproducible_and_imbalanced():
    x1, y1 = synthetic_dataset(2_000, seed=1)
    x2, y2 = synthetic_dataset(2_000, seed=1)
    assert np.array_equal(x1, x2)
    assert np.array_equal(y1, y2)
    assert abs(y1.mean() - FRAUD_SHARE) < 0.02


def test_model_separates_the_classes(model):
    assert model.holdout_auc > 0.9


def test_model_ranks_takeover_above_ordinary(model, ordinary, takeover):
    assert model.probability(takeover) > 0.8
    assert model.probability(ordinary) < 0.1
