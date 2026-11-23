package com.yuuna.music.data

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.*
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class ApiException(val status: Int, message: String) : IOException(message)

val musicHttpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()

suspend fun OkHttpClient.send(request: Request): Pair<Int, String> = suspendCancellableCoroutine { continuation ->
    val call = newCall(request)
    continuation.invokeOnCancellation { call.cancel() }
    call.enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (continuation.isActive) continuation.resumeWithException(e)
        }
        override fun onResponse(call: Call, response: Response) {
            response.use {
                try {
                    val result = it.code to it.body?.string().orEmpty()
                    if (continuation.isActive) continuation.resume(result)
                } catch (e: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(e)
                }
            }
        }
    })
}

fun requireSuccess(code: Int, body: String): String {
    if (code in 200..299) return body
    val message = when (code) {
        401 -> "Your session expired. Connect your account again."
        403 -> "Access denied. Check your API credentials and account permissions."
        404 -> "No active Spotify device. Open Spotify and start a song, then try again."
        429 -> "The service is busy. Please try again later."
        else -> "The service could not complete this request (HTTP $code)."
    }
    throw ApiException(code, message)
}
