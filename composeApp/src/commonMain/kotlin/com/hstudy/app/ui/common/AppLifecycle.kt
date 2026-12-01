package com.hstudy.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

private val fallbackOwner = object : LifecycleOwner {
    private val registry = LifecycleRegistry.createUnsafe(this).apply {
        currentState = Lifecycle.State.RESUMED
    }

    override val lifecycle: Lifecycle get() = registry
}

internal val LocalAppLifecycle = staticCompositionLocalOf { fallbackOwner.lifecycle }

@Composable
internal fun <T> Flow<T>.collectAsStateWithAppLifecycle(initialValue: T): State<T> =
    collectAsStateWithLifecycle(initialValue = initialValue, lifecycle = LocalAppLifecycle.current)

@Composable
internal fun <T> StateFlow<T>.collectAsStateWithAppLifecycle(): State<T> =
    collectAsStateWithAppLifecycle(initialValue = value)
