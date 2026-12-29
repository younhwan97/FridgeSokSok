package com.yh.fridgesoksok.remote.impl

import com.yh.fridgesoksok.remote.api.FridgeApiService
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.create

/** 레시피 신고 요청: 주소의 레시피 id 말고는 아무것도 보내지 않는다 */
class ReportRecipeRequestTest {

    private var request: Request? = null

    // 네트워크로 나가기 직전의 요청을 잡고 정해 둔 답을 준다
    private fun dataSource(code: Int, body: String): RemoteRecipeDataSourceImpl {
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            request = chain.request()
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("test")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }.build()
        val api = Retrofit.Builder()
            .baseUrl("https://example.com/api/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create<FridgeApiService>()
        return RemoteRecipeDataSourceImpl(api)
    }

    @Test
    fun `레시피 id 만 주소에 담아 빈 본문으로 보내야 한다`() = runBlocking {
        dataSource(200, """{"message":"OK","status":200,"data":null}""").reportRecipe("recipe-1")

        assertEquals("POST", request?.method)
        assertEquals("https://example.com/api/recipes/recipe-1/report", request?.url.toString())
        assertEquals(0L, request?.body?.contentLength())
    }

    @Test
    fun `본문이 없는 204 도 성공이어야 한다`() = runBlocking {
        dataSource(204, "").reportRecipe("recipe-1")
    }

    @Test
    fun `서버가 거부하면 상태 코드를 담은 예외여야 한다`() {
        val error = assertThrows(HttpException::class.java) {
            runBlocking { dataSource(404, """{"status":404}""").reportRecipe("recipe-1") }
        }
        assertEquals(404, error.code())
    }
}
