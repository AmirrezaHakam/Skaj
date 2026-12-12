package org.example.project.domain

import kotlin.time.Clock

actual fun currentEpochMillis(): Long = Clock.System.now().toEpochMilliseconds()
