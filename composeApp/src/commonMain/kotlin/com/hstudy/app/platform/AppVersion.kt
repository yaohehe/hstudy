package com.hstudy.app.platform

data class AppVersion(val name: String, val code: Int)

expect fun platformAppVersion(): AppVersion
