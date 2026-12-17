package com.kiberzapis.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserEntity::class,
        ChildEntity::class,
        LessonEntity::class,
        BookingEntity::class,
        GradeEntity::class,
        TransactionEntity::class,
        ReviewEntity::class,
        TopicEntity::class,
        GroupEntity::class,
        MaterialEntity::class,
        NotificationSettingsEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class KiberzapisDatabase : RoomDatabase() {
    abstract fun dao(): KiberzapisDao
}
