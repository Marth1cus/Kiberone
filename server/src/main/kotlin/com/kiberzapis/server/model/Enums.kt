package com.kiberzapis.server.model

enum class Role { PARENT, TEACHER, MANAGER }
enum class UserStatus { ACTIVE, BLOCKED }
enum class AgeCategory(val minAge: Int, val maxAge: Int, val title: String) {
    JUNIOR(6, 9, "младшая"),
    MIDDLE(10, 12, "средняя"),
    SENIOR(13, 14, "старшая")
}
enum class LessonStatus { SCHEDULED, CANCELLED }
enum class BookingStatus { ACTIVE, WAITING, CANCELLED }
enum class PushChannel { LESSONS, CYBERONS, REVIEWS }
