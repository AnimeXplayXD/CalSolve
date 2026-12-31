package com.cal.solve.units

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.setHTTPMethod
import platform.Foundation.setTimeoutInterval
import platform.Foundation.setValue
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.dispatch_semaphore_create
import platform.darwin.dispatch_semaphore_signal
import platform.darwin.dispatch_semaphore_wait
import platform.darwin.dispatch_time

@OptIn(ExperimentalForeignApi::class)
internal actual fun httpGet(urlStr: String, timeoutMs: Int): String {
    val url = NSURL(string = urlStr) ?: error("Invalid URL: $urlStr")
    val request = NSMutableURLRequest(uRL = url).apply {
        setHTTPMethod("GET")
        setTimeoutInterval(timeoutMs / 1000.0)
        setValue("application/json", forHTTPHeaderField = "Accept")
    }
    val semaphore = dispatch_semaphore_create(0)
    var body: String? = null
    var failure: String? = null

    val task = NSURLSession.sharedSession.dataTaskWithRequest(request) { data, response, err ->
        try {
            if (err != null) {
                failure = err.localizedDescription
            } else {
                val status = (response as? NSHTTPURLResponse)?.statusCode?.toInt() ?: -1
                if (status !in 200..299) {
                    failure = "HTTP $status from $urlStr"
                } else if (data == null) {
                    failure = "Empty response from $urlStr"
                } else {
                    body = NSString.create(data = data, encoding = NSUTF8StringEncoding)?.toString()
                        ?: run {
                            failure = "Failed to decode UTF-8 response from $urlStr"
                            null
                        }
                }
            }
        } finally {
            dispatch_semaphore_signal(semaphore)
        }
    }
    task.resume()
    val deadline = dispatch_time(DISPATCH_TIME_NOW, (timeoutMs.toLong() + 1_000L) * 1_000_000L)
    if (dispatch_semaphore_wait(semaphore, deadline) != 0L) {
        task.cancel()
        error("HTTP timeout after ${timeoutMs}ms for $urlStr")
    }
    failure?.let { error(it) }
    return body ?: error("Missing response body from $urlStr")
}
