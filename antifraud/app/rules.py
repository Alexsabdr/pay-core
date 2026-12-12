"""Explainable rules. Each one that fires adds a reason an analyst can read and check."""

from collections.abc import Callable
from dataclasses import dataclass

from app.schemas import TransferFeatures


@dataclass(frozen=True)
class Rule:
    name: str
    weight: float
    fires: Callable[[TransferFeatures, int], bool]
    reason: Callable[[TransferFeatures], str]


def _rub(minor: float) -> str:
    return f"{minor / 100:,.0f} ₽".replace(",", " ")


def _spike(f: TransferFeatures) -> float:
    return f.amount_minor / f.average_amount_minor if f.average_amount_minor else 0.0


RULES: tuple[Rule, ...] = (
    Rule(
        "drains_balance",
        0.35,
        lambda f, _: f.available_minor > 0 and f.amount_minor >= 0.9 * f.available_minor,
        lambda f: "Переводится почти весь доступный остаток",
    ),
    Rule(
        "amount_spike",
        0.4,
        lambda f, _: _spike(f) >= 5,
        lambda f: f"Сумма в {_spike(f):.0f} раз больше обычной для клиента ({_rub(f.average_amount_minor)})",
    ),
    Rule(
        "velocity",
        0.3,
        lambda f, _: f.transfers_last_hour >= 5,
        lambda f: f"Много переводов за последний час: {f.transfers_last_hour}",
    ),
    Rule(
        "young_account",
        0.25,
        lambda f, _: f.account_age_days < 7,
        lambda f: f"Счёт открыт {f.account_age_days} дн. назад",
    ),
    Rule(
        "night",
        0.15,
        lambda f, _: f.hour_of_day < 6,
        lambda f: f"Ночной перевод ({f.hour_of_day:02d}:00 по Москве)",
    ),
    Rule(
        "large_to_new_recipient",
        0.35,
        lambda f, large: f.new_recipient and f.amount_minor >= large,
        lambda f: f"Крупная сумма ({_rub(f.amount_minor)}) новому получателю",
    ),
)


def evaluate(features: TransferFeatures, large_amount_minor: int) -> tuple[float, list[str]]:
    """Combines fired rules as independent signals: 1 - Π(1 - w). Reasons go strongest first."""
    fired = sorted(
        (r for r in RULES if r.fires(features, large_amount_minor)), key=lambda r: r.weight, reverse=True
    )
    clean = 1.0
    for rule in fired:
        clean *= 1 - rule.weight
    return 1 - clean, [rule.reason(features) for rule in fired]
