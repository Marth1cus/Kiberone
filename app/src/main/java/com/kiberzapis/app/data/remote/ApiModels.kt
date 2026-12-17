package com.kiberzapis.app.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(
    val identifier: String,
    val password: String,
    val acceptedTermsVersion: String? = null,
)

@Serializable
data class RefreshRequest(val refreshToken: String)

@Serializable
data class PasswordRecoveryRequest(val email: String)

@Serializable
data class VerifyRecoveryCodeRequest(val email: String, val code: String)

@Serializable
data class CompleteRecoveryRequest(val resetToken: String, val newPassword: String)

@Serializable
data class RecoveryAcceptedResponse(val message: String)

@Serializable
data class RecoveryTokenResponse(val resetToken: String, val expiresAt: String)

@Serializable
data class UserDto(
    val id: Long,
    val email: String? = null,
    val phone: String? = null,
    val fullName: String,
    val role: String,
    val status: String,
    val bio: String = "",
    val experience: String = "",
    val wishes: String = "",
    val mustChangePassword: Boolean = false,
    val createdAt: String = "",
    val updatedAt: String = ""
)

@Serializable
data class PublicTeacherDto(
    val id: Long,
    val fullName: String,
    val bio: String = "",
    val experience: String = ""
)

@Serializable
data class AuthResponse(
    val accessToken: String,
    val refreshToken: String,
    val accessExpiresAt: String,
    val refreshExpiresAt: String,
    val user: UserDto
)

@Serializable
data class GroupDto(
    val id: Long,
    val name: String,
    val ageCategory: String,
    val ageRange: String,
    val teacherId: Long,
    val teacherName: String,
    val room: String
)

@Serializable
data class ChildDto(
    val id: Long,
    val parentId: Long,
    val parentName: String,
    val fullName: String,
    val birthDate: String,
    val age: Int,
    val groupId: Long? = null,
    val groupName: String? = null,
    val notes: String = ""
)

@Serializable
data class TopicDto(
    val id: Long,
    val title: String,
    val module: String,
    val description: String
)

@Serializable
data class LessonDto(
    val id: Long,
    val groupId: Long,
    val groupName: String,
    val teacherId: Long,
    val teacherName: String,
    val topicId: Long,
    val topic: String,
    val module: String,
    val description: String,
    val startsAt: String,
    val endsAt: String,
    val room: String,
    val capacity: Int,
    val activeBookings: Int,
    val freeSeats: Int,
    val status: String
)

@Serializable
data class BookingDto(
    val id: Long,
    val lessonId: Long,
    val childId: Long,
    val childName: String,
    val parentId: Long,
    val status: String,
    val createdAt: String,
    val cancelledAt: String? = null
)

@Serializable
data class GradeDto(
    val id: Long,
    val lessonId: Long,
    val childId: Long,
    val topic: String,
    val attended: Boolean,
    val score: Int? = null,
    val comment: String = "",
    val updatedAt: String
)

@Serializable
data class TransactionDto(
    val id: Long,
    val childId: Long,
    val amount: Int,
    val balanceAfter: Int,
    val reason: String,
    val createdBy: Long,
    val createdAt: String
)

@Serializable
data class ReviewDto(
    val id: Long,
    val teacherId: Long,
    val parentId: Long,
    val parentName: String,
    val rating: Int,
    val text: String,
    val replyText: String? = null,
    val repliedAt: String? = null,
    val createdAt: String,
    val updatedAt: String
)

@Serializable
data class MaterialDto(val id: Long, val title: String, val pdfUrl: String)

@Serializable
data class NotificationSettingsDto(
    val lessonsEnabled: Boolean,
    val cyberonsEnabled: Boolean,
    val reviewsEnabled: Boolean
)

@Serializable
data class BootstrapResponse(
    val serverTime: String,
    val currentUser: UserDto,
    val users: List<UserDto>,
    val teachers: List<PublicTeacherDto>,
    val children: List<ChildDto>,
    val groups: List<GroupDto>,
    val topics: List<TopicDto>,
    val lessons: List<LessonDto>,
    val bookings: List<BookingDto>,
    val grades: List<GradeDto>,
    val transactions: List<TransactionDto>,
    val reviews: List<ReviewDto>,
    val materials: List<MaterialDto>,
    val notificationSettings: NotificationSettingsDto
)

@Serializable
data class CreateUserRequest(
    val email: String? = null,
    val phone: String? = null,
    val password: String,
    val fullName: String,
    val role: String,
    val bio: String = "",
    val experience: String = "",
    val wishes: String = ""
)

@Serializable
data class UpdateUserRequest(
    val email: String? = null,
    val phone: String? = null,
    val fullName: String? = null,
    val role: String? = null,
    val status: String? = null,
    val newPassword: String? = null,
    val bio: String? = null,
    val experience: String? = null,
    val wishes: String? = null
)

@Serializable
data class UpdateProfileRequest(
    val fullName: String? = null,
    val phone: String? = null,
    val currentPassword: String? = null,
    val newPassword: String? = null,
    val bio: String? = null,
    val experience: String? = null,
    val wishes: String? = null
)

@Serializable
data class CreateChildRequest(
    val parentId: Long? = null,
    val fullName: String,
    val birthDate: String,
    val groupId: Long? = null,
    val notes: String = ""
)

@Serializable
data class UpdateChildRequest(
    val parentId: Long? = null,
    val fullName: String? = null,
    val birthDate: String? = null,
    val groupId: Long? = null,
    val notes: String? = null
)

@Serializable
data class CreateGroupRequest(
    val name: String,
    val ageCategory: String,
    val teacherId: Long,
    val room: String = "1"
)

@Serializable
data class UpdateGroupRequest(
    val name: String? = null,
    val ageCategory: String? = null,
    val teacherId: Long? = null,
    val room: String? = null
)

@Serializable
data class CreateTopicRequest(val title: String, val module: String, val description: String)

@Serializable
data class UpdateTopicRequest(
    val title: String? = null,
    val module: String? = null,
    val description: String? = null
)

@Serializable
data class CreateLessonRequest(
    val groupId: Long,
    val teacherId: Long? = null,
    val topicId: Long,
    val startsAt: String,
    val endsAt: String,
    val room: String = "1",
    val capacity: Int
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
    val status: String? = null
)

@Serializable
data class BookingRequest(val lessonId: Long, val childId: Long)

@Serializable
data class GradeRequest(val attended: Boolean, val score: Int? = null, val comment: String = "")

@Serializable
data class TransactionRequest(val amount: Int, val reason: String, val idempotencyKey: String)

@Serializable
data class ReviewRequest(val rating: Int, val text: String)

@Serializable
data class UpdateReviewRequest(val rating: Int? = null, val text: String? = null)

@Serializable
data class ReplyRequest(val text: String)

@Serializable
data class CreateMaterialRequest(val title: String, val pdfUrl: String, val teacherId: Long? = null)

@Serializable
data class UpdateMaterialRequest(val title: String? = null, val pdfUrl: String? = null)

@Serializable
data class PushTokenRequest(val deviceToken: String)

@Serializable
data class ApiErrorDto(
    val code: String = "",
    val message: String = "Ошибка сервера",
    val fieldErrors: Map<String, String> = emptyMap()
)
