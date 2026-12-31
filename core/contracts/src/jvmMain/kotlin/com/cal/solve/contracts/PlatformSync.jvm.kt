package com.cal.solve.contracts

actual class PlatformLock actual constructor()

actual fun <T> withPlatformLock(lock: PlatformLock, block: () -> T): T =
    synchronized(lock, block)
