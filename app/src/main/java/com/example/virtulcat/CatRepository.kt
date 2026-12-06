
package com.example.virtulcat

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class CatRepository {

    companion object {
        private const val MAX_ATTEMPTS = 3
        private const val MAX_RETRY_WAIT = 60_000L
    }

    suspend fun getRandomFact(): CatFactDto {
        var delayTime = 500L

        repeat(MAX_ATTEMPTS) { attempt ->
            try {
                return RetrofitInstance.catApi.getRandomCat()

            } catch (e: CancellationException) {
                throw e

            } catch (e: HttpException) {

                val code = e.code()

                val shouldRetry = code == 429 || code in 500..599

                if (!shouldRetry || attempt == MAX_ATTEMPTS - 1) {
                    throw e
                }

                val retryAfter = if (code == 429 || code == 503) {
                    parseRetryAfter(e.response()?.headers()?.get("Retry-After"))
                } else {
                    null
                }

                if (retryAfter != null && retryAfter > MAX_RETRY_WAIT) {
                    throw e
                }

                val waitTime = retryAfter ?: delayTime

                delay(waitTime)
                delayTime *= 2

            } catch (e: IOException) {

                val isTemporaryError =
                    e is SocketTimeoutException ||
                            e is SocketException ||
                            e is UnknownHostException

                if (!isTemporaryError || attempt == MAX_ATTEMPTS - 1) {
                    throw e
                }

                delay(delayTime)
                delayTime *= 2
            }
        }

        throw IOException("Не удалось получить факт о котиках")
    }

    private fun parseRetryAfter(value: String?): Long? {
        if (value == null) return null

        val seconds = value.toLongOrNull()

        if (seconds != null) {
            if (seconds < 0) return null

            if (seconds > MAX_RETRY_WAIT / 1000) {
                return MAX_RETRY_WAIT + 1
            }

            return seconds * 1000L
        }

        return try {
            val formatter = SimpleDateFormat(
                "EEE, dd MMM yyyy HH:mm:ss zzz",
                Locale.US
            )

            formatter.timeZone = TimeZone.getTimeZone("GMT")
            formatter.isLenient = false

            val date = formatter.parse(value) ?: return null

            (date.time - System.currentTimeMillis()).coerceAtLeast(0L)

        } catch (e: Exception) {
            null
        }
    }
}