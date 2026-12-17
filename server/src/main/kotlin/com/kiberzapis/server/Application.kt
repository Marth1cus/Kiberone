package com.kiberzapis.server

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.jwt
import io.ktor.server.netty.EngineMain
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.defaultheaders.DefaultHeaders
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction
import org.jetbrains.exposed.sql.transactions.transaction
import org.postgresql.util.PSQLException
import org.slf4j.event.Level
import com.kiberzapis.server.config.appConfig
import com.kiberzapis.server.db.DatabaseFactory
import com.kiberzapis.server.db.SeedData
import com.kiberzapis.server.db.TransactionalDatabase
import com.kiberzapis.server.routes.authRoutes
import com.kiberzapis.server.routes.catalogRoutes
import com.kiberzapis.server.routes.progressRoutes
import com.kiberzapis.server.routes.userRoutes
import com.kiberzapis.server.security.TokenService
import com.kiberzapis.server.service.ApiException
import com.kiberzapis.server.service.AuthService
import com.kiberzapis.server.service.BookingService
import com.kiberzapis.server.service.CatalogService
import com.kiberzapis.server.service.DataService
import com.kiberzapis.server.service.NotificationService
import com.kiberzapis.server.service.PasswordRecoveryMailer
import com.kiberzapis.server.service.PasswordRecoveryService
import com.kiberzapis.server.service.ProgressService
import com.kiberzapis.server.service.RustorePushClient
import com.kiberzapis.server.service.UserService
import java.time.Instant

fun main(args: Array<String>) = EngineMain.main(args)

fun Application.module() {
    val config = appConfig()
    val databaseFactory = DatabaseFactory(config)
    databaseFactory.migrate()
    val db = TransactionalDatabase(databaseFactory.database)
    runBlocking { SeedData(db, config).run() }

    val tokens = TokenService(config)
    val auth = AuthService(db, tokens, config.refreshDays)
    val recovery = PasswordRecoveryService(db, config, PasswordRecoveryMailer(config), auth)
    val data = DataService(db, config)
    val users = UserService(db, com.kiberzapis.server.security.Passwords, auth, data)
    val push = RustorePushClient(config)
    val notifications = NotificationService(db, config, push)
    val catalog = CatalogService(db, data, config)
    val bookings = BookingService(db, notifications)
    val progress = ProgressService(db, data, notifications)

    install(DefaultHeaders)
    install(CallLogging) { level = Level.INFO }
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false })
    }
    install(Authentication) {
        jwt("auth-jwt") {
            realm = "КиберЗапись API"
            verifier(tokens.verifier)
            validate { credential ->
                val userId = credential.payload.getClaim("userId").asLong()
                val sessionId = credential.payload.getClaim("sessionId").asString()
                if (userId != null && !sessionId.isNullOrBlank()) JWTPrincipal(credential.payload) else null
            }
        }
    }
    install(StatusPages) {
        exception<io.ktor.server.plugins.BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, com.kiberzapis.server.service.ErrorResponse("BAD_REQUEST", "Некорректный JSON или параметры запроса"))
        }
        exception<ApiException> { call, cause -> call.respond(cause.status, cause.response()) }
        exception<PSQLException> { call, cause ->
            call.application.log.error("Ошибка PostgreSQL", cause)
            if (cause.sqlState == "23505") {
                call.respond(HttpStatusCode.Conflict, com.kiberzapis.server.service.ErrorResponse("CONFLICT", "Запись с такими данными уже существует"))
            } else {
                call.respond(HttpStatusCode.InternalServerError, com.kiberzapis.server.service.ErrorResponse("DATABASE_ERROR", "Ошибка базы данных"))
            }
        }
        exception<Throwable> { call, cause ->
            call.application.log.error("Необработанная ошибка запроса", cause)
            call.respond(HttpStatusCode.InternalServerError, com.kiberzapis.server.service.ErrorResponse("INTERNAL_ERROR", "Внутренняя ошибка сервера"))
        }
    }

    routing {
        get("/health") {
            transaction(databaseFactory.database) { exec("SELECT 1") }
            call.respond(mapOf("status" to "ok", "time" to Instant.now().toString()))
        }
        route("/api/v1") {
            authRoutes(auth, data, recovery)
            authenticate("auth-jwt") {
                userRoutes(auth, data, users)
                catalogRoutes(auth, data, catalog)
                progressRoutes(auth, data, bookings, progress)
            }
        }
    }
    notifications.start(this)
    monitor.subscribe(ApplicationStopped) {
        push.close()
        databaseFactory.close()
    }
}
