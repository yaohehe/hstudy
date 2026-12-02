package com.hstudy.app.platform

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationWillResignActiveNotification

private val owner = object : LifecycleOwner {
    private val registry = LifecycleRegistry.createUnsafe(this).apply {
        currentState = Lifecycle.State.RESUMED
    }

    override val lifecycle: Lifecycle get() = registry
}

internal val iosAppLifecycle: Lifecycle get() = owner.lifecycle

fun installIosAppLifecycle() {
    val registry = owner.lifecycle as LifecycleRegistry
    NSNotificationCenter.defaultCenter.addObserverForName(
        UIApplicationWillResignActiveNotification,
        null,
        NSOperationQueue.mainQueue,
    ) {
        registry.currentState = Lifecycle.State.CREATED
    }
    NSNotificationCenter.defaultCenter.addObserverForName(
        UIApplicationDidBecomeActiveNotification,
        null,
        NSOperationQueue.mainQueue,
    ) {
        registry.currentState = Lifecycle.State.RESUMED
    }
}
