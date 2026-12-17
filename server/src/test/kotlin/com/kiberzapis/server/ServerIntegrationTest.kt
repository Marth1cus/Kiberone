package com.kiberzapis.server

import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.config.MapApplicationConfig
import io.ktor.server.testing.testApplication
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update
import com.kiberzapis.server.db.AuthSessions
import com.kiberzapis.server.db.NotificationJobs
import com.kiberzapis.server.db.PasswordRecoveries
import com.kiberzapis.server.db.Users
import com.kiberzapis.server.db.insertAndGetId
import com.kiberzapis.server.model.AgeCategory
import com.kiberzapis.server.model.AuthResponse
import com.kiberzapis.server.model.BookingDto
import com.kiberzapis.server.model.BookingRequest
import com.kiberzapis.server.model.BookingStatus
import com.kiberzapis.server.model.BootstrapResponse
import com.kiberzapis.server.model.ChildDto
import com.kiberzapis.server.model.CreateChildRequest
import com.kiberzapis.server.model.CreateGroupRequest
import com.kiberzapis.server.model.CreateLessonRequest
import com.kiberzapis.server.model.CreateTopicRequest
import com.kiberzapis.server.model.CreateUserRequest
import com.kiberzapis.server.model.CompleteRecoveryRequest
import com.kiberzapis.server.model.GradeDto
import com.kiberzapis.server.model.GradeRequest
import com.kiberzapis.server.model.GroupDto
import com.kiberzapis.server.model.LessonDto
import com.kiberzapis.server.model.LoginRequest
import com.kiberzapis.server.model.PasswordRecoveryRequest
import com.kiberzapis.server.model.PushTokenRequest
import com.kiberzapis.server.model.RecoveryAcceptedResponse
import com.kiberzapis.server.model.RecoveryTokenResponse
import com.kiberzapis.server.model.RefreshRequest
import com.kiberzapis.server.model.ReplyRequest
import com.kiberzapis.server.model.ReviewDto
import com.kiberzapis.server.model.ReviewRequest
import com.kiberzapis.server.model.Role
import com.kiberzapis.server.model.TopicDto
import com.kiberzapis.server.model.TransactionDto
import com.kiberzapis.server.model.TransactionRequest
import com.kiberzapis.server.model.UpdateUserRequest
import com.kiberzapis.server.model.UserDto
import com.kiberzapis.server.model.UserStatus
import com.kiberzapis.server.model.VerifyRecoveryCodeRequest
import com.kiberzapis.server.service.CURRENT_TERMS_VERSION
import com.kiberzapis.server.security.Passwords
import com.kiberzapis.server.security.RecoverySecurity
import com.kiberzapis.server.service.recoveryFromAddress
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.io.File

class ServerIntegrationTest {
    @Test
    fun passwordHashUsesArgon2idAndVerifies() {
        val encoded = Passwords.hash("Correct123!")
        assertTrue(encoded.startsWith("argon2id$"))
        assertTrue(Passwords.verify("Correct123!", encoded))
        assertTrue(!Passwords.verify("Wrong123!", encoded))
    }

    @Test
    fun smtpFromNameIsOptionalAndSeparateFromEmail() {
        val named = recoveryFromAddress("robot@example.ru", "КиберЗапись")
        assertEquals("robot@example.ru", named.address)
        assertEquals("КиберЗапись", named.personal)

        val withoutName = recoveryFromAddress("robot@example.ru", "")
        assertEquals("robot@example.ru", withoutName.address)
        assertNull(withoutName.personal)
    }

    @Test
    fun notificationPayloadSupportsPostgresJsonb() {
        val dataSource = postgres.getDatabase("postgres", "postgres")
        Flyway.configure().dataSource(dataSource).load().migrate()
        val database = Database.connect(dataSource)
        transaction(database) {
            val userId = Users.selectAll().where { Users.email eq "jsonb@test.ru" }.firstOrNull()?.get(Users.id)
                ?: Users.insertAndGetId {
                    it[email] = "jsonb@test.ru"
                    it[phone] = "+79990000009"
                    it[passwordHash] = Passwords.hash("User12345!")
                    it[fullName] = "Проверка JSONB"
                    it[role] = Role.PARENT.name
                }
            NotificationJobs.insert {
                it[type] = "TEST"
                it[NotificationJobs.userId] = userId
                it[channel] = "LESSONS"
                it[payload] = "{\"title\":\"Проверка\",\"data\":{\"route\":\"lessons\"}}"
                it[sendAt] = Instant.now()
                it[dedupeKey] = "jsonb-roundtrip-test"
            }
            val payload = NotificationJobs.selectAll().where { NotificationJobs.dedupeKey eq "jsonb-roundtrip-test" }
                .first()[NotificationJobs.payload]
            assertTrue(payload.contains("lessons"))
        }
    }

    @Test
    fun productionResetSqlKeepsOnlySelectedManager() {
        val dataSource = postgres.getDatabase("postgres", "postgres")
        Flyway.configure().dataSource(dataSource).load().migrate()
        val database = Database.connect(dataSource)
        transaction(database) {
            Users.insertAndGetId {
                it[email] = "reset-manager@test.ru"
                it[phone] = "+79990000010"
                it[passwordHash] = Passwords.hash("Manager123!")
                it[fullName] = "Сохраняемый менеджер"
                it[role] = Role.MANAGER.name
                it[deviceToken] = "reset-manager-device"
            }
            Users.insertAndGetId {
                it[email] = "reset-parent@test.ru"
                it[phone] = "+79990000011"
                it[passwordHash] = Passwords.hash("Parent123!")
                it[fullName] = "Удаляемый родитель"
                it[role] = Role.PARENT.name
            }
        }
        val scriptFile = File("scripts/reset-production-data.sh").takeIf(File::isFile)
            ?: File("server/scripts/reset-production-data.sh")
        val script = scriptFile.readText()
        val sql = script.substringAfter("<<'SQL'\n").substringBefore("\nSQL")
            .replace(":'manager_email'", "'reset-manager@test.ru'")
        assertTrue(sql.contains("BEGIN;") && sql.contains("COMMIT;"))

        dataSource.connection.use { connection ->
            connection.createStatement().use { statement -> statement.execute(sql) }
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT email, device_token FROM users").use { rows ->
                    assertTrue(rows.next())
                    assertEquals("reset-manager@test.ru", rows.getString("email"))
                    assertEquals(null, rows.getString("device_token"))
                    assertTrue(!rows.next())
                }
                statement.execute("DELETE FROM notification_settings; DELETE FROM users;")
            }
        }
    }

    @Test
    fun completeApiWorkflow() = testApplication {
        environment {
            config = MapApplicationConfig(
                "ktor.deployment.port" to "0",
                "database.url" to postgres.getJdbcUrl("postgres", "postgres"),
                "database.user" to "postgres",
                "database.password" to "",
                "security.jwtSecret" to "integration-test-secret-32-characters-long",
                "security.jwtIssuer" to "kiberzapis-test",
                "security.jwtAudience" to "kiberzapis-test-client",
                "security.accessMinutes" to "15",
                "security.refreshDays" to "30",
                "manager.email" to "manager@test.ru",
                "manager.phone" to "+79990000000",
                "manager.password" to "Manager123!",
                "manager.fullName" to "Тестовый менеджер",
                "server.timeZone" to "Europe/Moscow",
                "push.enabled" to "false",
                "push.projectId" to "",
                "push.serviceToken" to "",
                "push.baseUrl" to "https://vkpns.rustore.ru",
                "recovery.codeMinutes" to "10",
                "recovery.tokenMinutes" to "10",
                "mail.enabled" to "false",
                "mail.host" to "",
                "mail.port" to "587",
                "mail.username" to "",
                "mail.password" to "",
                "mail.from" to "",
                "mail.fromName" to "КиберЗапись",
                "mail.startTls" to "true",
                "mail.ssl" to "false",
            )
        }
        application { module() }
        val api = createClient { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }

        assertEquals(HttpStatusCode.OK, api.get("/health").status)
        assertEquals(HttpStatusCode(428, "Precondition Required"), api.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest("manager@test.ru", "Manager123!"))
        }.status)
        val managerAuth = api.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest("manager@test.ru", "Manager123!", CURRENT_TERMS_VERSION))
        }.body<AuthResponse>()
        val manager = managerAuth.user
        assertEquals(Role.MANAGER, manager.role)
        val emptyBootstrap = api.get("/api/v1/sync/bootstrap") { bearer(managerAuth.accessToken) }.body<BootstrapResponse>()
        assertTrue(emptyBootstrap.children.isEmpty())
        assertTrue(emptyBootstrap.lessons.isEmpty())
        assertTrue(emptyBootstrap.topics.isEmpty())
        assertTrue(emptyBootstrap.groups.isEmpty())

        suspend fun createUser(email: String, phone: String, role: Role): UserDto = api.post("/api/v1/users") {
            bearer(managerAuth.accessToken)
            contentType(ContentType.Application.Json)
            setBody(CreateUserRequest(email, phone, "User12345!", email.substringBefore('@'), role))
        }.body()

        val teacher = createUser("teacher@test.ru", "+79990000001", Role.TEACHER)
        val parent = createUser("parent@test.ru", "+79990000002", Role.PARENT)
        val duplicate = api.post("/api/v1/users") {
            bearer(managerAuth.accessToken)
            contentType(ContentType.Application.Json)
            setBody(CreateUserRequest("other@test.ru", "8 999 000-00-02", "User12345!", "Дубликат", Role.PARENT))
        }
        assertEquals(HttpStatusCode.Conflict, duplicate.status)

        val group = api.post("/api/v1/groups") {
            bearer(managerAuth.accessToken)
            contentType(ContentType.Application.Json)
            setBody(CreateGroupRequest("Тестовая группа", AgeCategory.JUNIOR, teacher.id))
        }.body<GroupDto>()
        val birthDate = LocalDate.now().minusYears(8).toString()
        val firstChild = api.post("/api/v1/children") {
            bearer(managerAuth.accessToken)
            contentType(ContentType.Application.Json)
            setBody(CreateChildRequest(parent.id, "Первый Ребёнок", birthDate, group.id))
        }.body<ChildDto>()
        val secondChild = api.post("/api/v1/children") {
            bearer(managerAuth.accessToken)
            contentType(ContentType.Application.Json)
            setBody(CreateChildRequest(parent.id, "Второй Ребёнок", birthDate, group.id))
        }.body<ChildDto>()
        val topic = api.post("/api/v1/topics") {
            bearer(managerAuth.accessToken)
            contentType(ContentType.Application.Json)
            setBody(CreateTopicRequest("Первая программа", "Основы", "Знакомство с алгоритмом и программой."))
        }.body<TopicDto>()
        val start = OffsetDateTime.now(ZoneOffset.UTC).plusDays(3)
        val lesson = api.post("/api/v1/lessons") {
            bearer(managerAuth.accessToken)
            contentType(ContentType.Application.Json)
            setBody(CreateLessonRequest(group.id, teacher.id, topic.id, start.toString(), start.plusHours(1).toString(), "1", 1))
        }.body<LessonDto>()

        val parentAuth = api.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest("+7 999 000-00-02", "User12345!", CURRENT_TERMS_VERSION))
        }.body<AuthResponse>()
        val firstBooking = api.post("/api/v1/bookings") {
            bearer(parentAuth.accessToken)
            contentType(ContentType.Application.Json)
            setBody(BookingRequest(lesson.id, firstChild.id))
        }.body<BookingDto>()
        assertEquals(BookingStatus.ACTIVE, firstBooking.status)
        val waiting = api.post("/api/v1/bookings") {
            bearer(parentAuth.accessToken)
            contentType(ContentType.Application.Json)
            setBody(BookingRequest(lesson.id, secondChild.id))
        }.body<BookingDto>()
        assertEquals(BookingStatus.WAITING, waiting.status)
        val cancelled = api.post("/api/v1/bookings/${firstBooking.id}/cancel") {
            bearer(managerAuth.accessToken)
        }.body<BookingDto>()
        assertEquals(BookingStatus.CANCELLED, cancelled.status)
        val promoted = api.get("/api/v1/bookings?childId=${secondChild.id}") {
            bearer(parentAuth.accessToken)
        }.body<List<BookingDto>>().single()
        assertEquals(BookingStatus.ACTIVE, promoted.status)

        val concurrentStart = OffsetDateTime.now(ZoneOffset.UTC).plusHours(2)
        val concurrentLesson = api.post("/api/v1/lessons") {
            bearer(managerAuth.accessToken)
            contentType(ContentType.Application.Json)
            setBody(CreateLessonRequest(group.id, teacher.id, topic.id, concurrentStart.toString(), concurrentStart.plusHours(1).toString(), "1", 1))
        }.body<LessonDto>()
        val concurrentBookings = coroutineScope {
            listOf(firstChild.id, secondChild.id).map { childId ->
                async {
                    api.post("/api/v1/bookings") {
                        bearer(parentAuth.accessToken)
                        contentType(ContentType.Application.Json)
                        setBody(BookingRequest(concurrentLesson.id, childId))
                    }.body<BookingDto>()
                }
            }.map { it.await() }
        }
        assertEquals(setOf(BookingStatus.ACTIVE, BookingStatus.WAITING), concurrentBookings.map { it.status }.toSet())
        val activeBooking = concurrentBookings.single { it.status == BookingStatus.ACTIVE }
        val waitingBooking = concurrentBookings.single { it.status == BookingStatus.WAITING }
        assertEquals(HttpStatusCode.Conflict, api.post("/api/v1/bookings/${activeBooking.id}/cancel") {
            bearer(parentAuth.accessToken)
        }.status)
        api.post("/api/v1/bookings/${activeBooking.id}/cancel") { bearer(managerAuth.accessToken) }
        assertEquals(BookingStatus.ACTIVE, api.get("/api/v1/bookings?childId=${waitingBooking.childId}&lessonId=${concurrentLesson.id}") {
            bearer(parentAuth.accessToken)
        }.body<List<BookingDto>>().single().status)

        val teacherAuth = api.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest("teacher@test.ru", "User12345!", CURRENT_TERMS_VERSION))
        }.body<AuthResponse>()
        assertTrue(api.get("/api/v1/bookings?status=CANCELLED") {
            bearer(teacherAuth.accessToken)
        }.body<List<BookingDto>>().isEmpty())
        val grade = api.put("/api/v1/lessons/${lesson.id}/children/${secondChild.id}/grade") {
            bearer(teacherAuth.accessToken)
            contentType(ContentType.Application.Json)
            setBody(GradeRequest(true, 5, "Отличная работа"))
        }.body<GradeDto>()
        assertEquals(5, grade.score)
        val operation = TransactionRequest(25, "Работа на занятии", "integration-operation-0001")
        val transaction = api.post("/api/v1/children/${secondChild.id}/transactions") {
            bearer(teacherAuth.accessToken)
            contentType(ContentType.Application.Json)
            setBody(operation)
        }.body<TransactionDto>()
        assertEquals(25, transaction.balanceAfter)
        val repeated = api.post("/api/v1/children/${secondChild.id}/transactions") {
            bearer(teacherAuth.accessToken)
            contentType(ContentType.Application.Json)
            setBody(operation)
        }.body<TransactionDto>()
        assertEquals(transaction.id, repeated.id)

        val review = api.post("/api/v1/teachers/${teacher.id}/reviews") {
            bearer(parentAuth.accessToken)
            contentType(ContentType.Application.Json)
            setBody(ReviewRequest(5, "Понятное объяснение и интересное занятие"))
        }.body<ReviewDto>()
        val replied = api.put("/api/v1/reviews/${review.id}/reply") {
            bearer(teacherAuth.accessToken)
            contentType(ContentType.Application.Json)
            setBody(ReplyRequest("Спасибо за обратную связь"))
        }.body<ReviewDto>()
        assertEquals("Спасибо за обратную связь", replied.replyText)
        createUser("another-parent@test.ru", "+79990000003", Role.PARENT)
        val otherParent = api.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest("another-parent@test.ru", "User12345!", CURRENT_TERMS_VERSION))
        }.body<AuthResponse>()
        val visibleReview = api.get("/api/v1/reviews?teacherId=${teacher.id}") {
            bearer(otherParent.accessToken)
        }.body<List<ReviewDto>>().single()
        assertEquals(0L, visibleReview.parentId)
        assertEquals("Родитель", visibleReview.parentName)
        assertEquals(review.text, visibleReview.text)


        assertEquals(HttpStatusCode.NoContent, api.put("/api/v1/devices/push-token") {
            bearer(teacherAuth.accessToken)
            contentType(ContentType.Application.Json)
            setBody(PushTokenRequest("rustore-test-device-token"))
        }.status)
        val unknownEmailResponse = api.post("/api/v1/auth/recovery/request") {
            contentType(ContentType.Application.Json)
            setBody(PasswordRecoveryRequest("unknown@test.ru"))
        }
        val recoveryResponse = api.post("/api/v1/auth/recovery/request") {
            contentType(ContentType.Application.Json)
            setBody(PasswordRecoveryRequest("teacher@test.ru"))
        }
        assertEquals(HttpStatusCode.OK, unknownEmailResponse.status)
        assertEquals(HttpStatusCode.OK, recoveryResponse.status)
        assertEquals(unknownEmailResponse.body<RecoveryAcceptedResponse>(), recoveryResponse.body<RecoveryAcceptedResponse>())

        val testSecret = "integration-test-secret-32-characters-long"
        val knownCode = "483920"
        val testDatabase = Database.connect(postgres.getDatabase("postgres", "postgres"))
        val recoveryId = transaction(testDatabase) {
            val row = PasswordRecoveries.selectAll().where {
                PasswordRecoveries.emailHash eq RecoverySecurity.emailHash(testSecret, "teacher@test.ru")
            }.single()
            assertTrue(row[PasswordRecoveries.codeHash] != knownCode)
            PasswordRecoveries.update({ PasswordRecoveries.id eq row[PasswordRecoveries.id] }) {
                it[codeHash] = RecoverySecurity.codeHash(testSecret, "teacher@test.ru", knownCode)
            }
            row[PasswordRecoveries.id]
        }
        assertEquals(HttpStatusCode.BadRequest, api.post("/api/v1/auth/recovery/verify") {
            contentType(ContentType.Application.Json)
            setBody(VerifyRecoveryCodeRequest("teacher@test.ru", "000000"))
        }.status)
        assertEquals(1, transaction(testDatabase) {
            PasswordRecoveries.selectAll().where { PasswordRecoveries.id eq recoveryId }.single()[PasswordRecoveries.attempts]
        })
        val recoveryToken = api.post("/api/v1/auth/recovery/verify") {
            contentType(ContentType.Application.Json)
            setBody(VerifyRecoveryCodeRequest("teacher@test.ru", knownCode))
        }.body<RecoveryTokenResponse>().resetToken
        assertEquals(HttpStatusCode.BadRequest, api.post("/api/v1/auth/recovery/verify") {
            contentType(ContentType.Application.Json)
            setBody(VerifyRecoveryCodeRequest("teacher@test.ru", knownCode))
        }.status)
        val newTeacherPassword = "NewTeacher123!"
        assertEquals(HttpStatusCode.OK, api.post("/api/v1/auth/recovery/reset") {
            contentType(ContentType.Application.Json)
            setBody(CompleteRecoveryRequest(recoveryToken, newTeacherPassword))
        }.status)
        assertEquals(HttpStatusCode.BadRequest, api.post("/api/v1/auth/recovery/reset") {
            contentType(ContentType.Application.Json)
            setBody(CompleteRecoveryRequest(recoveryToken, newTeacherPassword))
        }.status)
        assertEquals(HttpStatusCode.Unauthorized, api.get("/api/v1/auth/me") { bearer(teacherAuth.accessToken) }.status)
        assertEquals(HttpStatusCode.Unauthorized, api.post("/api/v1/auth/refresh") {
            contentType(ContentType.Application.Json)
            setBody(RefreshRequest(teacherAuth.refreshToken))
        }.status)
        transaction(testDatabase) {
            val teacherRow = Users.selectAll().where { Users.id eq teacher.id }.single()
            assertEquals(null, teacherRow[Users.deviceToken])
            assertTrue(AuthSessions.selectAll().where { AuthSessions.userId eq teacher.id }.all { it[AuthSessions.revokedAt] != null })
        }
        assertEquals(HttpStatusCode.OK, api.post("/api/v1/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest("teacher@test.ru", newTeacherPassword))
        }.status)

        assertEquals(HttpStatusCode.OK, api.post("/api/v1/auth/recovery/request") {
            contentType(ContentType.Application.Json)
            setBody(PasswordRecoveryRequest("parent@test.ru"))
        }.status)
        val parentRecoveryId = transaction(testDatabase) {
            val row = PasswordRecoveries.selectAll().where {
                PasswordRecoveries.emailHash eq RecoverySecurity.emailHash(testSecret, "parent@test.ru")
            }.single()
            PasswordRecoveries.update({ PasswordRecoveries.id eq row[PasswordRecoveries.id] }) {
                it[codeHash] = RecoverySecurity.codeHash(testSecret, "parent@test.ru", knownCode)
            }
            row[PasswordRecoveries.id]
        }
        repeat(5) {
            assertEquals(HttpStatusCode.BadRequest, api.post("/api/v1/auth/recovery/verify") {
                contentType(ContentType.Application.Json)
                setBody(VerifyRecoveryCodeRequest("parent@test.ru", "000000"))
            }.status)
        }
        transaction(testDatabase) {
            val row = PasswordRecoveries.selectAll().where { PasswordRecoveries.id eq parentRecoveryId }.single()
            assertEquals(5, row[PasswordRecoveries.attempts])
            assertTrue(row[PasswordRecoveries.usedAt] != null)
        }
        assertEquals(HttpStatusCode.BadRequest, api.post("/api/v1/auth/recovery/verify") {
            contentType(ContentType.Application.Json)
            setBody(VerifyRecoveryCodeRequest("parent@test.ru", knownCode))
        }.status)

        assertEquals(HttpStatusCode.Forbidden, api.get("/api/v1/materials") { bearer(parentAuth.accessToken) }.status)

        val blocked = api.patch("/api/v1/users/${parent.id}") {
            bearer(managerAuth.accessToken)
            contentType(ContentType.Application.Json)
            setBody(UpdateUserRequest(status = UserStatus.BLOCKED))
        }.body<UserDto>()
        assertEquals(UserStatus.BLOCKED, blocked.status)
        assertEquals(HttpStatusCode.Unauthorized, api.get("/api/v1/auth/me") { bearer(parentAuth.accessToken) }.status)

        val refreshed = api.post("/api/v1/auth/refresh") {
            contentType(ContentType.Application.Json)
            setBody(RefreshRequest(managerAuth.refreshToken))
        }.body<AuthResponse>()
        assertNotEquals(managerAuth.refreshToken, refreshed.refreshToken)
        assertEquals(HttpStatusCode.Unauthorized, api.post("/api/v1/auth/refresh") {
            contentType(ContentType.Application.Json)
            setBody(RefreshRequest(managerAuth.refreshToken))
        }.status)
        assertEquals(HttpStatusCode.NoContent, api.post("/api/v1/auth/logout") { bearer(refreshed.accessToken) }.status)
        assertEquals(HttpStatusCode.Unauthorized, api.get("/api/v1/auth/me") { bearer(refreshed.accessToken) }.status)
    }

    companion object {
        private lateinit var postgres: EmbeddedPostgres

        @JvmStatic
        @BeforeClass
        fun startPostgres() {
            postgres = EmbeddedPostgres.start()
        }

        @JvmStatic
        @AfterClass
        fun stopPostgres() {
            postgres.close()
        }
    }
}

private fun io.ktor.client.request.HttpRequestBuilder.bearer(token: String) {
    header(HttpHeaders.Authorization, "Bearer $token")
}
