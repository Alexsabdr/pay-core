import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI, Request

from app.config import get_settings
from app.model import train
from app.schemas import ScoreResponse, TransferFeatures
from app.scorer import Scorer

log = logging.getLogger("antifraud")


@asynccontextmanager
async def lifespan(app: FastAPI):
    settings = get_settings()
    model = train(settings.training_samples, settings.random_state)
    log.info("model %s trained, holdout AUC %.3f", model.version, model.holdout_auc)
    app.state.model = model
    app.state.scorer = Scorer(model, settings)
    yield


def create_app() -> FastAPI:
    app = FastAPI(title="paycore antifraud", version="0.1.0", lifespan=lifespan)

    @app.get("/health")
    def health(request: Request) -> dict[str, str]:
        return {"status": "ok", "model": request.app.state.model.version}

    @app.post("/api/v1/score")
    def score(features: TransferFeatures, request: Request) -> ScoreResponse:
        return request.app.state.scorer.score(features)

    return app


app = create_app()
