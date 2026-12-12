from app.config import Settings
from app.model import FraudModel
from app.rules import evaluate
from app.schemas import ScoreResponse, TransferFeatures

MODEL_ONLY_REASON = "Необычное сочетание признаков по оценке модели"


class Scorer:
    """Blends the rules (explainable) with the model (catches combinations no rule describes)."""

    def __init__(self, model: FraudModel, settings: Settings) -> None:
        self._model = model
        self._settings = settings

    def score(self, features: TransferFeatures) -> ScoreResponse:
        rules_score, reasons = evaluate(features, self._settings.large_amount_minor)
        model_score = self._model.probability(features)
        weight = self._settings.model_weight
        score = weight * model_score + (1 - weight) * rules_score
        if model_score >= 0.5 and not reasons:
            reasons = [MODEL_ONLY_REASON]
        return ScoreResponse(
            score=round(min(max(score, 0.0), 1.0), 4),
            reasons=reasons,
            rules_score=round(rules_score, 4),
            model_score=round(model_score, 4),
            model_version=self._model.version,
        )
