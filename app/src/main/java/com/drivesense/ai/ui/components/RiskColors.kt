package com.drivesense.ai.ui.components

import androidx.compose.ui.graphics.Color
import com.drivesense.ai.domain.model.RiskConfig
import com.drivesense.ai.ui.theme.DriveColors

/** The risk level in words for a stored 0..100 score. Same bands as the live levels. */
fun riskScoreLabel(score: Int, config: RiskConfig = RiskConfig()): String = when {
    score >= config.highRiskScore -> "High risk"
    score >= config.warningScore -> "Warning"
    score >= config.attentionScore -> "Attention"
    else -> "Safe"
}

/** Colour for a stored 0..100 risk score, using the same bands as the live risk levels. */
fun riskScoreColor(score: Int, config: RiskConfig = RiskConfig()): Color = when {
    score >= config.highRiskScore -> DriveColors.HighRisk
    score >= config.warningScore -> DriveColors.Warning
    score >= config.attentionScore -> DriveColors.Attention
    else -> DriveColors.Safe
}
