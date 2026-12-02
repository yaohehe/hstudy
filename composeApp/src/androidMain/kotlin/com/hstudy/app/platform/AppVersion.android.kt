package com.hstudy.app.platform

import com.hstudy.app.BuildConfig

actual fun platformAppVersion(): AppVersion =
    AppVersion(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)
