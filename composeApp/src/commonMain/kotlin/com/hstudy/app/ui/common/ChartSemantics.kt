package com.hstudy.app.ui.common

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

fun Modifier.chartSemantics(description: String): Modifier = semantics {
    contentDescription = description
}

fun Modifier.chartProgressSemantics(
    progress: Float,
    description: String,
    state: String? = null,
): Modifier = semantics {
    contentDescription = description
    progressBarRangeInfo = ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
    if (state != null) stateDescription = state
}
