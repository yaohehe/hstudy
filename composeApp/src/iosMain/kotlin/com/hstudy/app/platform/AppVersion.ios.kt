package com.hstudy.app.platform

import platform.Foundation.NSBundle

actual fun platformAppVersion(): AppVersion {
    val bundle = NSBundle.mainBundle
    val name = (bundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String).orEmpty()
    val code = (bundle.objectForInfoDictionaryKey("CFBundleVersion") as? String)?.toIntOrNull() ?: 0
    return AppVersion(name, code)
}
