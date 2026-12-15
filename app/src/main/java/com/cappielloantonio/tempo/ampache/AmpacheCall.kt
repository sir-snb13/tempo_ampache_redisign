package com.cappielloantonio.tempo.ampache

import android.os.Handler
import android.os.Looper
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Timeout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class AmpacheCall<T>(
    private val task: Callable<T>,
    private val requestUrl: String = "http://localhost/ampache"
) : Call<T> {

    companion object {
        private val executor: ExecutorService = Executors.newFixedThreadPool(
            Math.max(4, Runtime.getRuntime().availableProcessors())
        )
        private val mainHandler = Handler(Looper.getMainLooper())
    }

    private val executed = AtomicBoolean(false)
    private val canceled = AtomicBoolean(false)
    @Volatile
    private var runningFuture: java.util.concurrent.Future<*>? = null

    private fun buildSyntheticRawResponse(): okhttp3.Response {
        val req = Request.Builder().url(requestUrl).build()
        return okhttp3.Response.Builder()
            .request(req)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body("{}".toResponseBody("application/json".toMediaType()))
            .build()
    }

    @Throws(IOException::class)
    override fun execute(): Response<T> {
        if (!executed.compareAndSet(false, true)) {
            throw IllegalStateException("Already executed.")
        }
        if (canceled.get()) {
            throw IOException("Canceled")
        }
        try {
            val result = task.call()
            return Response.success(result, buildSyntheticRawResponse())
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException(e.message ?: "Ampache call failed", e)
        }
    }

    override fun enqueue(callback: Callback<T>) {
        if (!executed.compareAndSet(false, true)) {
            throw IllegalStateException("Already executed.")
        }
        runningFuture = executor.submit {
            if (canceled.get()) {
                mainHandler.post {
                    callback.onFailure(this@AmpacheCall, IOException("Canceled"))
                }
                return@submit
            }
            try {
                val result = task.call()
                val response = Response.success(result, buildSyntheticRawResponse())
                mainHandler.post {
                    if (!canceled.get()) {
                        callback.onResponse(this@AmpacheCall, response)
                    } else {
                        callback.onFailure(this@AmpacheCall, IOException("Canceled"))
                    }
                }
            } catch (t: Throwable) {
                mainHandler.post {
                    callback.onFailure(this@AmpacheCall, t)
                }
            }
        }
    }

    override fun isExecuted(): Boolean = executed.get()

    override fun cancel() {
        canceled.set(true)
        runningFuture?.cancel(true)
    }

    override fun isCanceled(): Boolean = canceled.get()

    override fun clone(): Call<T> = AmpacheCall(task, requestUrl)

    override fun request(): Request = Request.Builder().url(requestUrl).build()

    override fun timeout(): Timeout = Timeout.NONE
}
