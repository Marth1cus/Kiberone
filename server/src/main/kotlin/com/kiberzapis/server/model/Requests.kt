package com.kiberzapis.server.model

import kotlinx.serialization.Serializable

@Serializable data class LoginRequest(
    val identifier: String,
    val password: String,
    val acceptedTermsVersion: String? = null,
)
@Serializable data class RefreshRequest(val refreshToken: String)
@Serializable data class UpdateProfileRequest(
    val fullName: String? = null,
    val phone: String? = null,
    val currentPassword: String? = null,
    val newPassword: String? = null,
    val bio: String? = null,
    val experience: String? = null,
    val wishes: String? = null,
)
@Serializable data class ChangePasswordRequest(val currentPassword: String, val newPassword: String)

@Serializable
data class CreateUserRequest(
    val email: String? = null,
    val phone: String? = null,
    val password: String,
    val fullName: String,
    val role: Role,
    val bio: String = "",
    val experience: String = "",
    val wishes: String = "",
)

@Serializable
data class UpdateUserRequest(
    val email: String? = null,
    val phone: String? = null,
    val fullName: String? = null,
    val role: Role? = null,
    val status: UserStatus? = null,
    val newPassword: String? = null,
    val bio: String? = null,
    val experience: String? = null,
    val wishes: String? = null,
)

@Serializable data class ResetPasswordRequest(val newPassword: String)

@Serializable
data class CreateChildRequest(
    val parentId: Long? = null,
    val fullName: String,
    val birthDate: String,
    val groupId: Long? = null,
    val notes: String = "",
)

@Serializable
data class UpdateChildRequest(
    val parentId: Long? = null,
    val fullName: String? = null,
    val birthDate: String? = null,
    val groupId: Long? = null,
    val notes: String? = null,
)

@Serializable data class CreateGroupRequest(val name: String, val ageCategory: AgeCategory, val teacherId: Long, val room: String = "1")
@Serializable data class UpdateGroupRequest(val name: String? = null, val ageCategory: AgeCategory? = null, val teacherId: Long? = null, val room: String? = null)
@Serializable data class CreateTopicRequest(val title: String, val module: String, val description: String)
@Serializable data class UpdateTopicRequest(val title: String? = null, val module: String? = null, val description: String? = null)

@Serializable
data class CreateLessonRequest(
    val groupId: Long,
    val teacherId: Long? = null,
    val topicId: Long,
    val startsAt: String,
    val endsAt: String,
    val room: String = "1",
    val capacity: Int,
)

@Serializable
data class UpdateLessonRequest(
    val groupId: Long? = null,
    val teacherId: Long? = null,
    val topicId: Long? = null,
    val startsAt: String? = null,
    val endsAt: String? = null,
    val room: String? = null,
    val capacity: Int? = null,
    val status: LessonStatus? = null,
)

@Serializable data class BookingRequest(val lessonId: Long, val childId: Long)
@Serializable data class GradeRequest(val attended: Boolean, val score: Int? = null, val comment: String = "")
@Serializable data class TransactionRequest(val amount: Int, val reason: String, val idempotencyKey: String)
@Serializable data class ReviewRequest(val rating: Int, val text: String)
@Serializable data class UpdateReviewRequest(val rating: Int? = null, val text: String? = null)
@Serializable data class ReplyRequest(val text: String)
@Serializable data class CreateMaterialRequest(val title: String, val pdfUrl: String, val teacherId: Long? = null)
@Serializable data class UpdateMaterialRequest(val title: String? = null, val pdfUrl: String? = null)
@Serializable data class PushTokenRequest(val deviceToken: String)
@Serializable data class PasswordRecoveryRequest(val email: String)
@Serializable data class VerifyRecoveryCodeRequest(val email: String, val code: String)
@Serializable data class CompleteRecoveryRequest(val resetToken: String, val newPassword: String)
@Serializable data class RecoveryAcceptedResponse(val message: String)
@Serializable data class RecoveryTokenResponse(val resetToken: String, val expiresAt: String)

@Serializable
data class UpdateNotificationSettingsRequest(
    val lessonsEnabled: Boolean? = null,
    val cyberonsEnabled: Boolean? = null,
    val reviewsEnabled: Boolean? = null,
)
