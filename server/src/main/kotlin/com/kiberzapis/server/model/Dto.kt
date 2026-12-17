package com.kiberzapis.server.model

import kotlinx.serialization.Serializable

@Serializable
data class UserDto(
    val id: Long,
    val email: String? = null,
    val phone: String? = null,
    val fullName: String,
    val role: Role,
    val status: UserStatus,
    val bio: String = "",
    val experience: String = "",
    val wishes: String = "",
    val mustChangePassword: Boolean = false,
    val createdAt: String,
    val updatedAt: String,
)

@Serializable
data class PublicTeacherDto(
    val id: Long,
    val fullName: String,
    val bio: String = "",
    val experience: String = "",
)

@Serializable
data class AuthResponse(
    val accessToken: String,
    val refreshToken: String,
    val accessExpiresAt: String,
    val refreshExpiresAt: String,
    val user: UserDto,
)

@Serializable
data class GroupDto(
    val id: Long,
    val name: String,
    val ageCategory: AgeCategory,
    val ageRange: String,
    val teacherId: Long,
    val teacherName: String,
    val room: String,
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
    val notes: String = "",
)

@Serializable
data class TopicDto(
    val id: Long,
    val title: String,
    val module: String,
    val description: String,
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
    val status: LessonStatus,
)

@Serializable
data class BookingDto(
    val id: Long,
    val lessonId: Long,
    val childId: Long,
    val childName: String,
    val parentId: Long,
    val status: BookingStatus,
    val createdAt: String,
    val cancelledAt: String? = null,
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
    val updatedAt: String,
)

@Serializable
data class TransactionDto(
    val id: Long,
    val childId: Long,
    val amount: Int,
    val balanceAfter: Int,
    val reason: String,
    val createdBy: Long,
    val createdAt: String,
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
    val updatedAt: String,
)

@Serializable
data class MaterialDto(
    val id: Long,
    val title: String,
    val pdfUrl: String,
)

@Serializable
data class NotificationSettingsDto(
    val lessonsEnabled: Boolean,
    val cyberonsEnabled: Boolean,
    val reviewsEnabled: Boolean,
)

@Serializable
data class ChildProgressResponse(
    val child: ChildDto,
    val balance: Int,
    val grades: List<GradeDto>,
    val transactions: List<TransactionDto>,
    val bookings: List<BookingDto>,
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
    val notificationSettings: NotificationSettingsDto,
)
