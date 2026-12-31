package com.cal.solve.contracts

/**
 * Minimal cross-platform re-entrant lock backing [EphemeralAudioBuffer] so JVM/Android and iOS
 * share the exact same RAM-only audio wipe guarantees without pulling `atomicfu`.
 */
expect class PlatformLock()

expect fun <T> withPlatformLock(lock: PlatformLock, block: () -> T): T
