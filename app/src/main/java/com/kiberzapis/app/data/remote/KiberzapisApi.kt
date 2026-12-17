package com.kiberzapis.app.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

interface AuthApi {
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse

    @POST("auth/refresh")
    suspend fun refresh(@Body request: RefreshRequest): AuthResponse

    @POST("auth/recovery/request")
    suspend fun requestRecovery(@Body request: PasswordRecoveryRequest): RecoveryAcceptedResponse

    @POST("auth/recovery/verify")
    suspend fun verifyRecovery(@Body request: VerifyRecoveryCodeRequest): RecoveryTokenResponse

    @POST("auth/recovery/reset")
    suspend fun resetPassword(@Body request: CompleteRecoveryRequest): RecoveryAcceptedResponse
}

interface KiberzapisApi {
    @GET("sync/bootstrap")
    suspend fun bootstrap(): BootstrapResponse

    @POST("auth/logout")
    suspend fun logout()

    @PUT("devices/push-token")
    suspend fun updatePushToken(@Body request: PushTokenRequest)

    @PATCH("profile")
    suspend fun updateProfile(@Body request: UpdateProfileRequest): UserDto

    @POST("users")
    suspend fun createUser(@Body request: CreateUserRequest): UserDto

    @PATCH("users/{id}")
    suspend fun updateUser(@Path("id") id: Long, @Body request: UpdateUserRequest): UserDto

    @DELETE("users/{id}")
    suspend fun deleteUser(@Path("id") id: Long): UserDto

    @POST("children")
    suspend fun createChild(@Body request: CreateChildRequest): ChildDto

    @PATCH("children/{id}")
    suspend fun updateChild(@Path("id") id: Long, @Body request: UpdateChildRequest): ChildDto

    @DELETE("children/{id}")
    suspend fun deleteChild(@Path("id") id: Long)

    @POST("groups")
    suspend fun createGroup(@Body request: CreateGroupRequest): GroupDto

    @PATCH("groups/{id}")
    suspend fun updateGroup(@Path("id") id: Long, @Body request: UpdateGroupRequest): GroupDto

    @DELETE("groups/{id}")
    suspend fun deleteGroup(@Path("id") id: Long)

    @POST("topics")
    suspend fun createTopic(@Body request: CreateTopicRequest): TopicDto

    @PATCH("topics/{id}")
    suspend fun updateTopic(@Path("id") id: Long, @Body request: UpdateTopicRequest): TopicDto

    @DELETE("topics/{id}")
    suspend fun deleteTopic(@Path("id") id: Long)

    @POST("lessons")
    suspend fun createLesson(@Body request: CreateLessonRequest): LessonDto

    @PATCH("lessons/{id}")
    suspend fun updateLesson(@Path("id") id: Long, @Body request: UpdateLessonRequest): LessonDto

    @DELETE("lessons/{id}")
    suspend fun deleteLesson(@Path("id") id: Long)

    @POST("bookings")
    suspend fun book(@Body request: BookingRequest): BookingDto

    @POST("bookings/{id}/cancel")
    suspend fun cancelBooking(@Path("id") id: Long): BookingDto

    @PUT("lessons/{lessonId}/children/{childId}/grade")
    suspend fun saveGrade(
        @Path("lessonId") lessonId: Long,
        @Path("childId") childId: Long,
        @Body request: GradeRequest
    ): GradeDto

    @POST("children/{id}/transactions")
    suspend fun addTransaction(@Path("id") childId: Long, @Body request: TransactionRequest): TransactionDto

    @POST("teachers/{id}/reviews")
    suspend fun createReview(@Path("id") teacherId: Long, @Body request: ReviewRequest): ReviewDto

    @PATCH("reviews/{id}")
    suspend fun updateReview(@Path("id") id: Long, @Body request: UpdateReviewRequest): ReviewDto

    @DELETE("reviews/{id}")
    suspend fun deleteReview(@Path("id") id: Long)

    @PUT("reviews/{id}/reply")
    suspend fun replyToReview(@Path("id") id: Long, @Body request: ReplyRequest): ReviewDto

    @POST("materials")
    suspend fun createMaterial(@Body request: CreateMaterialRequest): MaterialDto

    @PATCH("materials/{id}")
    suspend fun updateMaterial(@Path("id") id: Long, @Body request: UpdateMaterialRequest): MaterialDto

    @DELETE("materials/{id}")
    suspend fun deleteMaterial(@Path("id") id: Long)

    @PUT("notification-settings")
    suspend fun updateNotificationSettings(@Body request: NotificationSettingsDto): NotificationSettingsDto
}
