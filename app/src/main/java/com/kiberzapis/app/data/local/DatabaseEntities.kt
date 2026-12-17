package com.kiberzapis.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

const val KIBERZAPIS_ROOM = "1"

enum class Role(val title: String) {
    PARENT("Родитель"),
    TEACHER("Преподаватель"),
    MANAGER("Менеджер")
}

enum class BookingStatus {
    ACTIVE,
    WAITING,
    CANCELLED
}

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val userId: Long = 0,
    val name: String,
    val email: String,
    val phone: String = "",
    val role: Role,
    val bio: String = "",
    val experience: String = "",
    val wishes: String = "",
    val active: Boolean = true,
    val mustChangePassword: Boolean = false
)

@Entity(tableName = "children", indices = [Index("parentId")])
data class ChildEntity(
    @PrimaryKey(autoGenerate = true) val childId: Long = 0,
    val parentId: Long,
    val name: String,
    val birthDate: String,
    val age: Int,
    val groupName: String,
    // поле оставлено для совместимости с первой версией базы
    val direction: String,
    val notes: String = "",
    val parentName: String = "",
    val groupId: Long? = null
)

@Entity(tableName = "lessons", indices = [Index("teacherId"), Index("date")])
data class LessonEntity(
    @PrimaryKey(autoGenerate = true) val lessonId: Long = 0,
    val title: String,
    val topic: String,
    val module: String,
    val description: String,
    val skills: String,
    val direction: String,
    val ageRange: String,
    val date: String,
    val startTime: String,
    val endTime: String,
    val room: String,
    val teacherId: Long,
    val teacherName: String,
    val groupName: String,
    val capacity: Int,
    val materialsUrl: String = "",
    val isCancelled: Boolean = false,
    val groupId: Long = 0,
    val topicId: Long = 0,
    val activeBookings: Int = 0
)

@Entity(
    tableName = "bookings",
    indices = [Index("lessonId"), Index("childId"), Index("parentId"), Index(value = ["lessonId", "childId", "status"])]
)
data class BookingEntity(
    @PrimaryKey(autoGenerate = true) val bookingId: Long = 0,
    val lessonId: Long,
    val childId: Long,
    val parentId: Long,
    val createdAt: String,
    val status: BookingStatus = BookingStatus.ACTIVE
)

@Entity(
    tableName = "grades",
    indices = [Index(value = ["childId", "lessonId"], unique = true)]
)
data class GradeEntity(
    @PrimaryKey(autoGenerate = true) val gradeId: Long = 0,
    val childId: Long,
    val lessonId: Long,
    val topic: String,
    val score: Int,
    val attended: Boolean,
    val comment: String = "",
    val date: String
)

@Entity(tableName = "transactions", indices = [Index("childId")])
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val transactionId: Long = 0,
    val childId: Long,
    val amount: Int,
    val reason: String,
    val date: String,
    val balanceAfter: Int = 0
)

@Entity(tableName = "reviews", indices = [Index("teacherId"), Index("parentId")])
data class ReviewEntity(
    @PrimaryKey(autoGenerate = true) val reviewId: Long = 0,
    val teacherId: Long,
    val parentId: Long,
    val parentName: String,
    val rating: Int,
    val text: String,
    val date: String,
    val teacherReply: String = ""
)

@Entity(tableName = "topics")
data class TopicEntity(
    @PrimaryKey(autoGenerate = true) val topicId: Long = 0,
    val title: String,
    val module: String,
    val description: String,
    val direction: String,
    val skills: String
)

@Entity(tableName = "groups")
data class GroupEntity(
    @PrimaryKey(autoGenerate = true) val groupId: Long = 0,
    val name: String,
    val direction: String,
    val ageRange: String,
    val teacherId: Long,
    val room: String,
    val teacherName: String = "",
    val ageCategory: String = ""
)

@Entity(tableName = "materials")
data class MaterialEntity(
    @PrimaryKey val materialId: Long,
    val title: String,
    val pdfUrl: String
)

@Entity(tableName = "notification_settings")
data class NotificationSettingsEntity(
    @PrimaryKey val userId: Long,
    val lessonsEnabled: Boolean = true,
    val cyberonsEnabled: Boolean = true,
    val reviewsEnabled: Boolean = true
)
