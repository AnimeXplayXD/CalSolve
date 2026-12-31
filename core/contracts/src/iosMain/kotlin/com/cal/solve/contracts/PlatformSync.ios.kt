package com.cal.solve.contracts

import platform.Foundation.NSRecursiveLock

actual class PlatformLock actual constructor() {
    internal val nativeLock = NSRecursiveLock()
}

actual fun <T> withPlatformLock(lock: PlatformLock, block: () -> T): T {
    lock.nativeLock.lock()
    return try {
        block()
    } finally {
        lock.nativeLock.unlock()
    }
}
