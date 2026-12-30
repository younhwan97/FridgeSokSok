package com.yh.fridgesoksok.remote.impl

import com.yh.fridgesoksok.remote.api.FridgeApiService
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.create

/** What a scan sends: every picture as a part of its own, all in one request. */
class UploadReceiptRequestTest {

    private val requests = mutableListOf<Request>()

    // Catches the request just before it would leave, and gives a made-up answer
    private val dataSource = RemoteFoodDataSourceImpl(
        Retrofit.Builder()
            .baseUrl("https://example.com/api/")
            .client(OkHttpClient.Builder().addInterceptor { chain ->
                requests += chain.request()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("test")
                    .body("""{"message":"OK","status":200,"data":[]}""".toResponseBody("application/json".toMediaType()))
                    .build()
            }.build())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create<FridgeApiService>()
    )

    @Test
    fun `one, two and three pictures make that many parts of one request`() {
        val pictures = listOf("first", "second", "third").map { it.toByteArray() }
        for (count in 1..3) {
            requests.clear()

            runBlocking { dataSource.uploadReceiptImages(pictures.take(count)) }

            val request = requests.single()
            assertEquals("/api/receipts/upload", request.url.encodedPath)
            val parts = (request.body as MultipartBody).parts
            assertEquals(listOf("first", "second", "third").take(count), parts.map { Buffer().apply { it.body.writeTo(this) }.readUtf8() })
            parts.forEach {
                assertEquals("form-data; name=\"file\"; filename=\"image.jpg\"", it.headers?.get("Content-Disposition"))
                assertEquals("image/jpeg".toMediaType(), it.body.contentType())
            }
        }
    }
}
