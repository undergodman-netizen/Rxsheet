package com.example.data.csv

import com.example.domain.csv.StreamingCsvParserCore
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

object RemoteCsvStreamOpener {

    const val INDIAN_MEDICINE_GITHUB_URL = StreamingCsvParserCore.INDIAN_MEDICINE_GITHUB_URL
    const val INDIAN_MEDICINE_FILE_NAME = StreamingCsvParserCore.INDIAN_MEDICINE_FILE_NAME

    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 30_000
    private const val MAX_REDIRECTS = 5

    data class OpenedRemoteStream(
        val inputStream: InputStream,
        val contentLengthBytes: Long,
        private val connection: HttpURLConnection
    ) : Closeable {
        override fun close() {
            runCatching { inputStream.close() }
            runCatching { connection.disconnect() }
        }
    }

    fun openStream(rawOrBlobUrl: String): OpenedRemoteStream {
        var currentUrl = StreamingCsvParserCore.normalizeGitHubRawUrl(rawOrBlobUrl)
        var redirects = 0

        while (true) {
            val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "text/csv,text/plain,*/*")
                setRequestProperty("User-Agent", "RxSheet-Android/1.0")
            }

            val status = connection.responseCode
            if (status in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirect response ($status) missing Location header.")
                }
                if (++redirects > MAX_REDIRECTS) {
                    throw IOException("Too many HTTP redirects while fetching CSV.")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                continue
            }

            if (status !in 200..299) {
                val msg = connection.responseMessage ?: "HTTP $status"
                connection.disconnect()
                throw IOException("Download failed ($status $msg). Check internet connection.")
            }

            val contentType = connection.contentType.orEmpty().lowercase()
            if (contentType.contains("text/html")) {
                connection.disconnect()
                throw IOException("Remote URL returned an HTML page instead of a raw CSV file.")
            }

            val totalBytes = connection.contentLengthLong
            return OpenedRemoteStream(
                inputStream = connection.inputStream,
                contentLengthBytes = totalBytes,
                connection = connection
            )
        }
    }
}
