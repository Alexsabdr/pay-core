import pytest

from app.rules import evaluate


def test_ordinary_payment_fires_nothing(ordinary):
    score, reasons = evaluate(ordinary, 5_000_000)
    assert score == 0
    assert reasons == []


def test_takeover_fires_every_rule_strongest_first(takeover):
    score, reasons = evaluate(takeover, 5_000_000)
    assert len(reasons) == 6
    assert reasons[0].startswith("Сумма в 26 раз")
    assert score > 0.85


def test_signals_combine_as_independent_probabilities(ordinary):
    night = ordinary.model_copy(update={"hour_of_day": 2})
    score, reasons = evaluate(night, 5_000_000)
    assert score == pytest.approx(0.15)
    assert reasons == ["Ночной перевод (02:00 по Москве)"]

    night_and_young = night.model_copy(update={"account_age_days": 1})
    score, _ = evaluate(night_and_young, 5_000_000)
    assert score == pytest.approx(1 - 0.85 * 0.75)


def test_large_amount_matters_only_for_new_recipients(ordinary):
    known = ordinary.model_copy(update={"amount_minor": 6_000_000, "average_amount_minor": 5_000_000})
    assert evaluate(known, 5_000_000)[1] == []
    new = known.model_copy(update={"new_recipient": True})
    assert evaluate(new, 5_000_000)[1] == ["Крупная сумма (60 000 ₽) новому получателю"]
