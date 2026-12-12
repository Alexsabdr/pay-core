package com.paycore.risk;

import java.util.List;

public record RiskAssessment(double score, List<String> reasons, RiskDecision decision, boolean fallback) {}
