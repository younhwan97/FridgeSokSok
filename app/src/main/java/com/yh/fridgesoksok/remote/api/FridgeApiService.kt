package com.yh.fridgesoksok.remote.api

import com.yh.fridgesoksok.remote.model.ApiUsageResponse
import com.yh.fridgesoksok.remote.model.CommonResponse
import com.yh.fridgesoksok.remote.model.FcmRequest
import com.yh.fridgesoksok.remote.model.FoodAddRequest
import com.yh.fridgesoksok.remote.model.FoodResponse
import com.yh.fridgesoksok.remote.model.FridgeResponse
import com.yh.fridgesoksok.remote.model.TokenResponse
import com.yh.fridgesoksok.remote.model.ReceiptResponse
import com.yh.fridgesoksok.remote.model.RecipeRequest
import com.yh.fridgesoksok.remote.model.RecipeResponse
import com.yh.fridgesoksok.remote.model.ServerStatusResponse
import com.yh.fridgesoksok.remote.model.UserCreateRequest
import com.yh.fridgesoksok.remote.model.UserProfileRequest
import com.yh.fridgesoksok.remote.model.UserProfileResponse
import com.yh.fridgesoksok.remote.model.UserResponse
import com.yh.fridgesoksok.remote.model.UserSettingRequest
import com.yh.fridgesoksok.remote.model.UserSettingResponse
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface FridgeApiService {
    /* ********************************************************** */
    /* ************************ Food API ************************ */
    @Headers("Content-Type: application/json")
    @POST("foods")
    suspend fun addFoods(
        @Query("fridgeId") fridgeId: String,
        @Body foodList: List<FoodAddRequest>
    ): CommonResponse<List<FoodResponse>>

    @GET("foods/fridge/{fridgeId}")
    suspend fun getFoods(
        @Path("fridgeId") fridgeId: String
    ): CommonResponse<List<FoodResponse>>

    @PATCH("foods/{foodId}")
    suspend fun updateFood(
        @Path("foodId") foodId: String,
        @Query("itemName") itemName: String,
        @Query("expiryDate") expiryDate: String,
        @Query("categoryId") categoryId: Int,
        @Query("count") count: Int,
        @Query("storage") storage: String,
    ): CommonResponse<FoodResponse>

    @DELETE("foods/{foodId}")
    suspend fun deleteFood(
        @Path("foodId") foodId: String
    ): CommonResponse<Any>

    /* ************************************************************* */
    /* ************************ Receipt API ************************ */
    @Multipart
    @POST("receipts/upload")
    suspend fun uploadReceiptImage(
        @Part file: MultipartBody.Part,
        // Newer category ids this app shows ("18,19"); the server keeps them on matching items
        @Query("categories") categories: String
    ): CommonResponse<List<ReceiptResponse>>

    /* ************************************************************* */
    /* ************************ Fridge API ************************ */
    @GET("fridges")
    suspend fun getFridges(): CommonResponse<List<FridgeResponse>>

    @POST("fridges")
    suspend fun createFridge(
        @Query("fridgeName") fridgeName: String
    ): CommonResponse<FridgeResponse>

    @DELETE("fridges")
    suspend fun deleteAllFridges(): CommonResponse<Any>

    @DELETE("fridges/{fridgeId}")
    suspend fun deleteFridge(
        @Path("fridgeId") fridgeId: String
    ): CommonResponse<Any>

    @PATCH("fridges/{fridgeId}")
    suspend fun updateFridgeName(
        @Path("fridgeId") fridgeId: String,
        @Query("newName") newName: String
    ): CommonResponse<FridgeResponse>

    /* ************************************************************* */
    /* ************************ User API *************************** */
    @GET("status")
    suspend fun getServerStatus(
    ): CommonResponse<ServerStatusResponse>

    // 요청 바디 없음 (서버가 임의 username 으로 temp 계정 생성)
    @POST("users/create")
    suspend fun createTmpUser(): CommonResponse<UserResponse>

    @GET("users/user/default-fridge")
    suspend fun getUserDefaultFridge(
        @Header("Authorization") token: String
    ): CommonResponse<FridgeResponse>

    @PUT("users/settings")
    suspend fun updateUserSettings(
        @Body userSettingRequest: UserSettingRequest
    ): CommonResponse<UserSettingResponse>

    @GET("users/settings")
    suspend fun getUserSettings(): CommonResponse<UserSettingResponse>

    @POST("users/edit")
    suspend fun updateUser(
        @Body userProfileRequest: UserProfileRequest
    ): CommonResponse<UserProfileResponse>

    @GET("users/api-usage")
    suspend fun getApiUsage(): CommonResponse<ApiUsageResponse>

    @DELETE("users/delete")
    suspend fun deleteUser(): CommonResponse<Boolean>

    /* ************************************************************* */
    /* ************************ Oauth API ************************** */
    @Headers("Content-Type: application/json")
    @POST("auth/{provider}")
    suspend fun createUserOnServer(
        @Path("provider") provider: String,
        @Body userCreateRequest: UserCreateRequest
    ): CommonResponse<UserResponse>

    @POST("auth/refresh")
    suspend fun reissueUserToken(): CommonResponse<TokenResponse>

    @GET("auth/validateRefreshToken")
    suspend fun validateUserToken(): CommonResponse<Boolean>

    /* ************************************************************* */
    /* ************************ Recipe API ************************* */
    @Headers("Content-Type: application/json")
    @POST("recipes")
    suspend fun createRecipe(
        @Body recipeRequest: RecipeRequest
    ): CommonResponse<RecipeResponse>

    @Headers("Content-Type: application/json")
    @POST("recipes/from-fridge")
    suspend fun createRecipeFromFridge(): CommonResponse<RecipeResponse>

    @GET("recipes")
    suspend fun getRecipes(): CommonResponse<List<RecipeResponse>>

    @DELETE("recipes/{recipeId}")
    suspend fun deleteRecipe(
        @Path("recipeId") recipeId: String
    ): CommonResponse<Boolean>

    // The recipe id is all that is sent. Response<Unit>: any 2xx counts, whatever the body is (or none)
    @POST("recipes/{recipeId}/report")
    suspend fun reportRecipe(
        @Path("recipeId") recipeId: String
    ): Response<Unit>

    /* ************************************************************* */
    /* ************************ FCM API(TEST) ********************** */
    @Headers("Content-Type: application/json")
    @POST("fcm/send/user")
    suspend fun sendFcmTest(
        @Body fcmRequest: FcmRequest
    ): CommonResponse<String>
}