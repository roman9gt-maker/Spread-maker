package com.roman.arbiwatch

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

object Http {
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .build()

    /** Пробует адреса по очереди, возвращает тело первого успешного ответа. */
    suspend fun get(vararg urls: String): String = withContext(Dispatchers.IO) {
        var last: Exception? = null
        for (u in urls) {
            try {
                val req = Request.Builder().url(u).header("Accept", "application/json").build()
                val body = client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IOException("HTTP " + resp.code)
                    resp.body?.string() ?: ""
                }
                if (body.isNotEmpty()) return@withContext body
                last = IOException("пустой ответ")
            } catch (e: Exception) {
                last = e
            }
        }
        throw (last ?: IOException("нет адреса"))
    }
}
