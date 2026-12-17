package com.kiberzapis.server.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.plugins.origin
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import com.kiberzapis.server.model.CompleteRecoveryRequest
import com.kiberzapis.server.model.LoginRequest
import com.kiberzapis.server.model.PasswordRecoveryRequest
import com.kiberzapis.server.model.PushTokenRequest
import com.kiberzapis.server.model.RefreshRequest
import com.kiberzapis.server.model.VerifyRecoveryCodeRequest
import com.kiberzapis.server.service.AuthService
import com.kiberzapis.server.service.DataService
import com.kiberzapis.server.service.PasswordRecoveryService

fun Route.authRoutes(auth: AuthService, data: DataService, recovery: PasswordRecoveryService) {
    post("/auth/login") { call.respond(auth.login(call.receive<LoginRequest>())) }
    post("/auth/refresh") { call.respond(auth.refresh(call.receive<RefreshRequest>().refreshToken)) }
    post("/auth/recovery/request") {
        // В production API доступен только через локальный Nginx, который передаёт X-Forwarded-For.
        val forwardedIp = call.request.headers["X-Forwarded-For"]?.substringBefore(',')?.trim()
        val remoteIp = forwardedIp?.takeIf(String::isNotBlank) ?: call.request.origin.remoteAddress
        call.respond(recovery.requestCode(call.receive<PasswordRecoveryRequest>(), remoteIp))
    }
    post("/auth/recovery/verify") { call.respond(recovery.verifyCode(call.receive<VerifyRecoveryCodeRequest>())) }
    post("/auth/recovery/reset") { call.respond(recovery.resetPassword(call.receive<CompleteRecoveryRequest>())) }
    authenticate("auth-jwt") {
        get("/auth/me") {
            val user = auth.requireUser(call)
            call.respond(data.bootstrap(user).currentUser)
        }
        post("/auth/logout") {
            auth.requireUser(call)
            auth.logout(call)
            call.respond(HttpStatusCode.NoContent)
        }
        put("/devices/push-token") {
            val user = auth.requireUser(call)
            val request = call.receive<PushTokenRequest>()
            auth.updatePushToken(user.id, request.deviceToken)
            call.respond(HttpStatusCode.NoContent)
        }
    }
}
