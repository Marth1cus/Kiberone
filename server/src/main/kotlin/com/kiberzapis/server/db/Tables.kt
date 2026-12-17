package com.kiberzapis.server.db

import org.jetbrains.exposed.sql.ColumnType
import org.jetbrains.exposed.sql.Table
import org.postgresql.util.PGobject
import org.jetbrains.exposed.sql.javatime.date
import org.jetbrains.exposed.sql.javatime.timestamp
import java.time.Instant

object Users : Table("users") {
    val id = long("id").autoIncrement()
    val email = varchar("email", 255).nullable()
    val phone = varchar("phone", 32).nullable()
    val passwordHash = text("password_hash")
    val fullName = varchar("full_name", 150)
    val role = varchar("role", 20)
    val status = varchar("status", 20).default("ACTIVE")
    val bio = text("bio").default("")
    val experience = varchar("experience", 255).default("")
    val wishes = text("wishes").default("")
    val deviceToken = text("device_token").nullable()
    val deviceTokenUpdatedAt = timestamp("device_token_updated_at").nullable()
    val mustChangePassword = bool("must_change_password").default(false)
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
    val deletedAt = timestamp("deleted_at").nullable()
    override val primaryKey = PrimaryKey(id)
}

object TermsAcceptances : Table("terms_acceptances") {
    val userId = long("user_id") references Users.id
    val version = varchar("version", 32)
    val acceptedAt = timestamp("accepted_at")
    override val primaryKey = PrimaryKey(userId, version)
}

object AuthSessions : Table("auth_sessions") {
    val id = uuid("id")
    val userId = long("user_id") references Users.id
    val refreshTokenHash = text("refresh_token_hash").uniqueIndex()
    val expiresAt = timestamp("expires_at")
    val revokedAt = timestamp("revoked_at").nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val lastUsedAt = timestamp("last_used_at").clientDefault { Instant.now() }
    override val primaryKey = PrimaryKey(id)
}

object Groups : Table("groups") {
    val id = long("id").autoIncrement()
    val name = varchar("name", 150)
    val ageCategory = varchar("age_category", 20)
    val teacherId = long("teacher_id") references Users.id
    val room = varchar("room", 50).default("1")
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
    val deletedAt = timestamp("deleted_at").nullable()
    override val primaryKey = PrimaryKey(id)
}

object Children : Table("children") {
    val id = long("id").autoIncrement()
    val parentId = long("parent_id") references Users.id
    val fullName = varchar("full_name", 150)
    val birthDate = date("birth_date")
    val groupId = long("group_id").references(Groups.id).nullable()
    val notes = text("notes").default("")
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
    val deletedAt = timestamp("deleted_at").nullable()
    override val primaryKey = PrimaryKey(id)
}

object Topics : Table("topics") {
    val id = long("id").autoIncrement()
    val title = varchar("title", 200)
    val module = varchar("module", 200)
    val description = text("description")
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
    val deletedAt = timestamp("deleted_at").nullable()
    override val primaryKey = PrimaryKey(id)
}

object Lessons : Table("lessons") {
    val id = long("id").autoIncrement()
    val groupId = long("group_id") references Groups.id
    val teacherId = long("teacher_id") references Users.id
    val topicId = long("topic_id") references Topics.id
    val startsAt = timestamp("starts_at")
    val endsAt = timestamp("ends_at")
    val room = varchar("room", 50).default("1")
    val capacity = integer("capacity")
    val status = varchar("status", 20).default("SCHEDULED")
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
    val deletedAt = timestamp("deleted_at").nullable()
    override val primaryKey = PrimaryKey(id)
}

object Bookings : Table("bookings") {
    val id = long("id").autoIncrement()
    val lessonId = long("lesson_id") references Lessons.id
    val childId = long("child_id") references Children.id
    val status = varchar("status", 20)
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
    val cancelledAt = timestamp("cancelled_at").nullable()
    override val primaryKey = PrimaryKey(id)
}

object Grades : Table("grades") {
    val id = long("id").autoIncrement()
    val lessonId = long("lesson_id") references Lessons.id
    val childId = long("child_id") references Children.id
    val attended = bool("attended")
    val score = short("score").nullable()
    val comment = text("comment").default("")
    val createdBy = long("created_by") references Users.id
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
    override val primaryKey = PrimaryKey(id)
}

object CyberonTransactions : Table("cyberon_transactions") {
    val id = long("id").autoIncrement()
    val childId = long("child_id") references Children.id
    val amount = integer("amount")
    val reason = varchar("reason", 300)
    val createdBy = long("created_by") references Users.id
    val idempotencyKey = varchar("idempotency_key", 100).uniqueIndex()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    override val primaryKey = PrimaryKey(id)
}

object Reviews : Table("reviews") {
    val id = long("id").autoIncrement()
    val teacherId = long("teacher_id") references Users.id
    val parentId = long("parent_id") references Users.id
    val rating = short("rating")
    val text = varchar("text", 500)
    val replyText = varchar("reply_text", 500).nullable()
    val repliedBy = long("replied_by").references(Users.id).nullable()
    val repliedAt = timestamp("replied_at").nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
    val deletedAt = timestamp("deleted_at").nullable()
    override val primaryKey = PrimaryKey(id)
}

object Materials : Table("materials") {
    val id = long("id").autoIncrement()
    val title = varchar("title", 200)
    val pdfUrl = text("pdf_url")
    val createdBy = long("created_by") references Users.id
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
    val deletedAt = timestamp("deleted_at").nullable()
    override val primaryKey = PrimaryKey(id)
}

object NotificationSettings : Table("notification_settings") {
    val userId = long("user_id") references Users.id
    val lessonsEnabled = bool("lessons_enabled").default(true)
    val cyberonsEnabled = bool("cyberons_enabled").default(true)
    val reviewsEnabled = bool("reviews_enabled").default(true)
    val updatedAt = timestamp("updated_at").clientDefault { Instant.now() }
    override val primaryKey = PrimaryKey(userId)
}

object PasswordRecoveries : Table("password_recoveries") {
    val id = uuid("id")
    val userId = long("user_id").references(Users.id).nullable()
    val emailHash = varchar("email_hash", 64)
    val codeHash = text("code_hash")
    val resetTokenHash = varchar("reset_token_hash", 64).nullable().uniqueIndex()
    val requestIp = varchar("request_ip", 64)
    val expiresAt = timestamp("expires_at")
    val resetTokenExpiresAt = timestamp("reset_token_expires_at").nullable()
    val attempts = integer("attempts").default(0)
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val verifiedAt = timestamp("verified_at").nullable()
    val usedAt = timestamp("used_at").nullable()
    override val primaryKey = PrimaryKey(id)
}

object JsonbColumnType : ColumnType<String>() {
    override fun sqlType(): String = "JSONB"
    override fun valueFromDB(value: Any): String = when (value) {
        is PGobject -> value.value ?: "{}"
        else -> value.toString()
    }
    override fun notNullValueToDB(value: String): Any = PGobject().apply {
        type = "jsonb"
        this.value = value
    }
}

object NotificationJobs : Table("notification_jobs") {
    val id = long("id").autoIncrement()
    val type = varchar("type", 60)
    val userId = long("user_id") references Users.id
    val channel = varchar("channel", 20)
    val payload = registerColumn<String>("payload", JsonbColumnType)
    val sendAt = timestamp("send_at")
    val status = varchar("status", 20).default("PENDING")
    val dedupeKey = varchar("dedupe_key", 255).uniqueIndex()
    val attempts = integer("attempts").default(0)
    val lastError = text("last_error").nullable()
    val createdAt = timestamp("created_at").clientDefault { Instant.now() }
    val sentAt = timestamp("sent_at").nullable()
    override val primaryKey = PrimaryKey(id)
}
