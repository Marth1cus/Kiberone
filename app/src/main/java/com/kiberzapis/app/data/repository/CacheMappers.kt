package com.kiberzapis.app.data.repository

import com.kiberzapis.app.data.local.BookingEntity
import com.kiberzapis.app.data.local.BookingStatus
import com.kiberzapis.app.data.local.ChildEntity
import com.kiberzapis.app.data.local.GradeEntity
import com.kiberzapis.app.data.local.GroupEntity
import com.kiberzapis.app.data.local.LessonEntity
import com.kiberzapis.app.data.local.MaterialEntity
import com.kiberzapis.app.data.local.NotificationSettingsEntity
import com.kiberzapis.app.data.local.ReviewEntity
import com.kiberzapis.app.data.local.Role
import com.kiberzapis.app.data.local.TopicEntity
import com.kiberzapis.app.data.local.TransactionEntity
import com.kiberzapis.app.data.local.UserEntity
import com.kiberzapis.app.data.remote.BootstrapResponse
import com.kiberzapis.app.data.remote.ChildDto
import com.kiberzapis.app.data.remote.GradeDto
import com.kiberzapis.app.data.remote.GroupDto
import com.kiberzapis.app.data.remote.LessonDto
import com.kiberzapis.app.data.remote.PublicTeacherDto
import com.kiberzapis.app.data.remote.ReviewDto
import com.kiberzapis.app.data.remote.TopicDto
import com.kiberzapis.app.data.remote.TransactionDto
import com.kiberzapis.app.data.remote.UserDto
import com.kiberzapis.app.domain.ChildProfilePolicy
import java.time.Instant
import java.time.ZoneId

internal val SCHOOL_ZONE: ZoneId = ZoneId.of("Europe/Moscow")

internal fun UserDto.toEntity() = UserEntity(
    userId = id,
    name = fullName,
    email = email.orEmpty(),
    phone = phone.orEmpty(),
    role = Role.valueOf(role),
    bio = bio,
    experience = experience,
    wishes = wishes,
    active = status == "ACTIVE",
    mustChangePassword = mustChangePassword
)

internal fun PublicTeacherDto.toEntity() = UserEntity(
    userId = id,
    name = fullName,
    email = "",
    phone = "",
    role = Role.TEACHER,
    bio = bio,
    experience = experience,
    active = true
)

internal fun ChildDto.toEntity() = ChildEntity(
    childId = id,
    parentId = parentId,
    name = fullName,
    birthDate = ChildProfilePolicy.toDisplayDate(birthDate),
    age = age,
    groupName = groupName.orEmpty(),
    direction = "",
    notes = notes,
    parentName = parentName,
    groupId = groupId
)

internal fun GroupDto.toEntity() = GroupEntity(
    groupId = id,
    name = name,
    direction = "",
    ageRange = ageRange,
    teacherId = teacherId,
    room = room,
    teacherName = teacherName,
    ageCategory = ageCategory
)

internal fun TopicDto.toEntity() = TopicEntity(
    topicId = id,
    title = title,
    module = module,
    description = description,
    direction = "",
    skills = ""
)

internal fun LessonDto.toEntity(): LessonEntity {
    val start = Instant.parse(startsAt).atZone(SCHOOL_ZONE)
    val end = Instant.parse(endsAt).atZone(SCHOOL_ZONE)
    return LessonEntity(
        lessonId = id,
        title = groupName,
        topic = topic,
        module = module,
        description = description,
        skills = "",
        direction = groupName,
        ageRange = "",
        date = start.toLocalDate().toString(),
        startTime = start.toLocalTime().toString().substring(0, 5),
        endTime = end.toLocalTime().toString().substring(0, 5),
        room = room,
        teacherId = teacherId,
        teacherName = teacherName,
        groupName = groupName,
        capacity = capacity,
        materialsUrl = "",
        isCancelled = status == "CANCELLED",
        groupId = groupId,
        topicId = topicId,
        activeBookings = activeBookings
    )
}

internal fun com.kiberzapis.app.data.remote.BookingDto.toEntity() = BookingEntity(
    bookingId = id,
    lessonId = lessonId,
    childId = childId,
    parentId = parentId,
    createdAt = createdAt,
    status = BookingStatus.valueOf(status)
)

internal fun GradeDto.toEntity() = GradeEntity(
    gradeId = id,
    childId = childId,
    lessonId = lessonId,
    topic = topic,
    score = score ?: 0,
    attended = attended,
    comment = comment,
    date = Instant.parse(updatedAt).atZone(SCHOOL_ZONE).toLocalDate().toString()
)

internal fun TransactionDto.toEntity() = TransactionEntity(
    transactionId = id,
    childId = childId,
    amount = amount,
    reason = reason,
    date = Instant.parse(createdAt).atZone(SCHOOL_ZONE).toLocalDate().toString(),
    balanceAfter = balanceAfter
)

internal fun ReviewDto.toEntity() = ReviewEntity(
    reviewId = id,
    teacherId = teacherId,
    parentId = parentId,
    parentName = parentName,
    rating = rating,
    text = text,
    date = Instant.parse(createdAt).atZone(SCHOOL_ZONE).toLocalDate().toString(),
    teacherReply = replyText.orEmpty()
)

internal fun BootstrapResponse.userEntities(): List<UserEntity> {
    val detailed = (users + currentUser).associate { it.id to it.toEntity() }
    val publicTeachers = teachers.map { it.toEntity() }
    return (publicTeachers + detailed.values).associateBy { it.userId }.values.toList()
}

internal fun BootstrapResponse.settingsEntity() = NotificationSettingsEntity(
    userId = currentUser.id,
    lessonsEnabled = notificationSettings.lessonsEnabled,
    cyberonsEnabled = notificationSettings.cyberonsEnabled,
    reviewsEnabled = notificationSettings.reviewsEnabled
)
