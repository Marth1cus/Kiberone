package com.kiberzapis.server.model

import org.jetbrains.exposed.sql.ResultRow
import com.kiberzapis.server.db.AuthSessions
import com.kiberzapis.server.db.Bookings
import com.kiberzapis.server.db.Children
import com.kiberzapis.server.db.CyberonTransactions
import com.kiberzapis.server.db.Grades
import com.kiberzapis.server.db.Groups
import com.kiberzapis.server.db.Lessons
import com.kiberzapis.server.db.Materials
import com.kiberzapis.server.db.NotificationSettings
import com.kiberzapis.server.db.Reviews
import com.kiberzapis.server.db.Topics
import com.kiberzapis.server.db.Users
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId

fun ResultRow.toUserDto() = UserDto(
    id = this[Users.id],
    email = this[Users.email],
    phone = this[Users.phone],
    fullName = this[Users.fullName],
    role = Role.valueOf(this[Users.role]),
    status = UserStatus.valueOf(this[Users.status]),
    bio = this[Users.bio],
    experience = this[Users.experience],
    wishes = this[Users.wishes],
    mustChangePassword = this[Users.mustChangePassword],
    createdAt = this[Users.createdAt].toString(),
    updatedAt = this[Users.updatedAt].toString(),
)

fun ResultRow.toPublicTeacherDto() = PublicTeacherDto(
    id = this[Users.id],
    fullName = this[Users.fullName],
    bio = this[Users.bio],
    experience = this[Users.experience],
)

fun ResultRow.toGroupDto() = GroupDto(
    id = this[Groups.id],
    name = this[Groups.name],
    ageCategory = AgeCategory.valueOf(this[Groups.ageCategory]),
    ageRange = AgeCategory.valueOf(this[Groups.ageCategory]).let { "${it.minAge}–${it.maxAge} лет" },
    teacherId = this[Groups.teacherId],
    teacherName = this[Users.fullName],
    room = this[Groups.room],
)

fun ResultRow.toChildDto(zone: ZoneId): ChildDto {
    val birthDate = this[Children.birthDate]
    return ChildDto(
        id = this[Children.id],
        parentId = this[Children.parentId],
        parentName = this[Users.fullName],
        fullName = this[Children.fullName],
        birthDate = birthDate.toString(),
        age = Period.between(birthDate, LocalDate.now(zone)).years,
        groupId = this[Children.groupId],
        groupName = this.getOrNull(Groups.name),
        notes = this[Children.notes],
    )
}

fun ResultRow.toTopicDto() = TopicDto(
    id = this[Topics.id],
    title = this[Topics.title],
    module = this[Topics.module],
    description = this[Topics.description],
)

fun ResultRow.toLessonDto(activeBookings: Int) = LessonDto(
    id = this[Lessons.id],
    groupId = this[Lessons.groupId],
    groupName = this[Groups.name],
    teacherId = this[Lessons.teacherId],
    teacherName = this[Users.fullName],
    topicId = this[Lessons.topicId],
    topic = this[Topics.title],
    module = this[Topics.module],
    description = this[Topics.description],
    startsAt = this[Lessons.startsAt].toString(),
    endsAt = this[Lessons.endsAt].toString(),
    room = this[Lessons.room],
    capacity = this[Lessons.capacity],
    activeBookings = activeBookings,
    freeSeats = (this[Lessons.capacity] - activeBookings).coerceAtLeast(0),
    status = LessonStatus.valueOf(this[Lessons.status]),
)

fun ResultRow.toBookingDto() = BookingDto(
    id = this[Bookings.id],
    lessonId = this[Bookings.lessonId],
    childId = this[Bookings.childId],
    childName = this[Children.fullName],
    parentId = this[Children.parentId],
    status = BookingStatus.valueOf(this[Bookings.status]),
    createdAt = this[Bookings.createdAt].toString(),
    cancelledAt = this[Bookings.cancelledAt]?.toString(),
)

fun ResultRow.toGradeDto() = GradeDto(
    id = this[Grades.id],
    lessonId = this[Grades.lessonId],
    childId = this[Grades.childId],
    topic = this[Topics.title],
    attended = this[Grades.attended],
    score = this[Grades.score]?.toInt(),
    comment = this[Grades.comment],
    updatedAt = this[Grades.updatedAt].toString(),
)

fun ResultRow.toTransactionDto(balanceAfter: Int) = TransactionDto(
    id = this[CyberonTransactions.id],
    childId = this[CyberonTransactions.childId],
    amount = this[CyberonTransactions.amount],
    balanceAfter = balanceAfter,
    reason = this[CyberonTransactions.reason],
    createdBy = this[CyberonTransactions.createdBy],
    createdAt = this[CyberonTransactions.createdAt].toString(),
)

fun ResultRow.toReviewDto(exposeAuthor: Boolean = true) = ReviewDto(
    id = this[Reviews.id],
    teacherId = this[Reviews.teacherId],
    parentId = if (exposeAuthor) this[Reviews.parentId] else 0,
    parentName = if (exposeAuthor) this[Users.fullName] else "Родитель",
    rating = this[Reviews.rating].toInt(),
    text = this[Reviews.text],
    replyText = this[Reviews.replyText],
    repliedAt = this[Reviews.repliedAt]?.toString(),
    createdAt = this[Reviews.createdAt].toString(),
    updatedAt = this[Reviews.updatedAt].toString(),
)

fun ResultRow.toMaterialDto() = MaterialDto(
    id = this[Materials.id],
    title = this[Materials.title],
    pdfUrl = this[Materials.pdfUrl],
)

fun ResultRow.toNotificationSettingsDto() = NotificationSettingsDto(
    lessonsEnabled = this[NotificationSettings.lessonsEnabled],
    cyberonsEnabled = this[NotificationSettings.cyberonsEnabled],
    reviewsEnabled = this[NotificationSettings.reviewsEnabled],
)
