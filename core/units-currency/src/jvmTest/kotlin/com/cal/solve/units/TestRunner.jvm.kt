package com.cal.solve.units

import kotlinx.coroutines.runBlocking

internal actual fun runTestBlock(block: suspend () -> Unit) = runBlocking { block() }
