package com.kiberzapis.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface KiberzapisDao {
    @Query("SELECT COUNT(*) FROM users")
    suspend fun countUsers(): Int

    @Query("SELECT * FROM users ORDER BY name")
    fun observeUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE userId = :id")
    suspend fun getUser(id: Long): UserEntity?

    @Query("SELECT * FROM users WHERE email = :email COLLATE NOCASE LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: UserEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUsers(users: List<UserEntity>)

    @Update
    suspend fun updateUser(user: UserEntity)

    @Delete
    suspend fun deleteUser(user: UserEntity)

    @Query("SELECT * FROM children ORDER BY name")
    fun observeChildren(): Flow<List<ChildEntity>>

    @Query("SELECT * FROM children WHERE childId = :id")
    suspend fun getChild(id: Long): ChildEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertChild(child: ChildEntity): Long

    @Insert
    suspend fun insertChildren(children: List<ChildEntity>)

    @Update
    suspend fun updateChild(child: ChildEntity)

    @Delete
    suspend fun deleteChild(child: ChildEntity)

    @Query("DELETE FROM bookings WHERE childId = :childId")
    suspend fun deleteChildBookings(childId: Long)

    @Query("DELETE FROM grades WHERE childId = :childId")
    suspend fun deleteChildGrades(childId: Long)

    @Query("DELETE FROM transactions WHERE childId = :childId")
    suspend fun deleteChildTransactions(childId: Long)

    @Query("SELECT * FROM lessons ORDER BY date, startTime")
    fun observeLessons(): Flow<List<LessonEntity>>

    @Query("SELECT * FROM lessons WHERE lessonId = :id")
    suspend fun getLesson(id: Long): LessonEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveLesson(lesson: LessonEntity): Long

    @Insert
    suspend fun insertLessons(lessons: List<LessonEntity>)

    @Delete
    suspend fun deleteLesson(lesson: LessonEntity)

    @Query("DELETE FROM bookings WHERE lessonId = :lessonId")
    suspend fun deleteLessonBookings(lessonId: Long)

    @Query("SELECT * FROM bookings ORDER BY createdAt DESC")
    fun observeBookings(): Flow<List<BookingEntity>>

    @Query("SELECT * FROM bookings WHERE lessonId = :lessonId")
    suspend fun getLessonBookings(lessonId: Long): List<BookingEntity>

    @Query("SELECT * FROM bookings WHERE bookingId = :id")
    suspend fun getBooking(id: Long): BookingEntity?

    @Query("SELECT * FROM bookings WHERE lessonId = :lessonId AND childId = :childId AND status IN ('ACTIVE', 'WAITING') LIMIT 1")
    suspend fun findExistingBooking(lessonId: Long, childId: Long): BookingEntity?

    @Query("SELECT COUNT(*) FROM bookings WHERE lessonId = :lessonId AND status = 'ACTIVE'")
    suspend fun activeBookingCount(lessonId: Long): Int

    @Query("SELECT * FROM bookings WHERE lessonId = :lessonId AND status = 'WAITING' ORDER BY createdAt LIMIT 1")
    suspend fun nextWaiting(lessonId: Long): BookingEntity?

    @Insert
    suspend fun insertBooking(booking: BookingEntity): Long

    @Insert
    suspend fun insertBookings(bookings: List<BookingEntity>)

    @Update
    suspend fun updateBooking(booking: BookingEntity)

    @Query("SELECT * FROM grades ORDER BY date DESC")
    fun observeGrades(): Flow<List<GradeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveGrade(grade: GradeEntity): Long

    @Insert
    suspend fun insertGrades(grades: List<GradeEntity>)

    @Query("SELECT * FROM transactions ORDER BY date DESC, transactionId DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Insert
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Insert
    suspend fun insertTransactions(transactions: List<TransactionEntity>)

    @Query("SELECT * FROM reviews ORDER BY date DESC, reviewId DESC")
    fun observeReviews(): Flow<List<ReviewEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveReview(review: ReviewEntity): Long

    @Insert
    suspend fun insertReviews(reviews: List<ReviewEntity>)

    @Update
    suspend fun updateReview(review: ReviewEntity)

    @Delete
    suspend fun deleteReview(review: ReviewEntity)

    @Query("SELECT * FROM topics ORDER BY module, title")
    fun observeTopics(): Flow<List<TopicEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveTopic(topic: TopicEntity): Long

    @Insert
    suspend fun insertTopics(topics: List<TopicEntity>)

    @Delete
    suspend fun deleteTopic(topic: TopicEntity)

    @Query("SELECT * FROM groups ORDER BY name")
    fun observeGroups(): Flow<List<GroupEntity>>

    @Query("SELECT * FROM groups WHERE name = :name LIMIT 1")
    suspend fun findGroupByName(name: String): GroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveGroup(group: GroupEntity): Long

    @Insert
    suspend fun insertGroups(groups: List<GroupEntity>)

    @Delete
    suspend fun deleteGroup(group: GroupEntity)

    @Query("SELECT * FROM materials ORDER BY title")
    fun observeMaterials(): Flow<List<MaterialEntity>>

    @Query("SELECT * FROM notification_settings WHERE userId = :userId")
    fun observeNotificationSettings(userId: Long): Flow<NotificationSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun cacheUsers(users: List<UserEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun cacheChildren(children: List<ChildEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun cacheLessons(lessons: List<LessonEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun cacheBookings(bookings: List<BookingEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun cacheGrades(grades: List<GradeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun cacheTransactions(transactions: List<TransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun cacheReviews(reviews: List<ReviewEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun cacheTopics(topics: List<TopicEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun cacheGroups(groups: List<GroupEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun cacheMaterials(materials: List<MaterialEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun cacheNotificationSettings(settings: NotificationSettingsEntity)

    @Query("DELETE FROM users")
    suspend fun clearUsers()

    @Query("DELETE FROM children")
    suspend fun clearChildren()

    @Query("DELETE FROM lessons")
    suspend fun clearLessons()

    @Query("DELETE FROM bookings")
    suspend fun clearBookings()

    @Query("DELETE FROM grades")
    suspend fun clearGrades()

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("DELETE FROM reviews")
    suspend fun clearReviews()

    @Query("DELETE FROM topics")
    suspend fun clearTopics()

    @Query("DELETE FROM groups")
    suspend fun clearGroups()

    @Query("DELETE FROM materials")
    suspend fun clearMaterials()

    @Query("DELETE FROM notification_settings")
    suspend fun clearNotificationSettings()
}
