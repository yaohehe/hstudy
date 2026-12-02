package com.hstudy.app.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test

class ChartSemanticsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun progressChartExposesValuePhaseAndDescription() {
        compose.setContent {
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .chartProgressSemantics(0.25f, "Focus: 10:00 remaining", "Focus")
                    .testTag("progress-chart")
            )
        }

        compose.onNodeWithTag("progress-chart")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf("Focus: 10:00 remaining")))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Focus"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(0.25f, 0f..1f)))
    }

    @Test
    fun trendChartExposesLocalizedSummary() {
        compose.setContent {
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .chartSemantics("Settled 120, pending 30")
                    .testTag("trend-chart")
            )
        }

        val node = compose.onNodeWithTag("trend-chart").fetchSemanticsNode()
        val description = node.config.getOrNull(SemanticsProperties.ContentDescription)
        require(description == listOf("Settled 120, pending 30"))
        require(node.config.getOrNull(SemanticsProperties.StateDescription) == null)
    }
}
