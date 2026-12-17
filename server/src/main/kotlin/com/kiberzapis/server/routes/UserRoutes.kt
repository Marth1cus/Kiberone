package com.kiberzapis.server.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import com.kiberzapis.server.model.CreateUserRequest
import com.kiberzapis.server.model.NotificationSettingsDto
import com.kiberzapis.server.model.Role
import com.kiberzapis.server.model.UpdateProfileRequest
import com.kiberzapis.server.model.UpdateUserRequest
import com.kiberzapis.server.model.UserStatus
import com.kiberzapis.server.service.AuthService
import com.kiberzapis.server.service.DataService
import com.kiberzapis.server.service.UserService
import com.kiberzapis.server.service.badRequest
import com.kiberzapis.server.service.parseEnum

fun Route.userRoutes(auth: AuthService, data: DataService, users: UserService) {
    get("/users") {
        auth.requireRole(call, Role.MANAGER)
        call.respond(data.users(
            role = call.request.queryParameters["role"]?.let { parseEnum<Role>(it, "role") },
            status = call.request.queryParameters["status"]?.let { parseEnum<UserStatus>(it, "status") },
            query = call.request.queryParameters["query"],
        ))
    }
    post("/users") {
        auth.requireRole(call, Role.MANAGER)
        call.respond(HttpStatusCode.Created, users.create(call.receive<CreateUserRequest>()))
    }
    patch("/users/{id}") {
        val manager = auth.requireRole(call, Role.MANAGER)
        call.respond(users.update(manager.id, call.pathId(), call.receive<UpdateUserRequest>()))
    }
    delete("/users/{id}") {
        val manager = auth.requireRole(call, Role.MANAGER)
        call.respond(users.delete(manager.id, call.pathId()))
    }
    patch("/profile") {
        val user = auth.requireUser(call)
        call.respond(users.updateProfile(user.id, call.receive<UpdateProfileRequest>()))
    }
    get("/notification-settings") {
        val user = auth.requireUser(call)
        call.respond(data.settings(user.id))
    }
    put("/notification-settings") {
        val user = auth.requireUser(call)
        call.respond(users.updateSettings(user.id, call.receive<NotificationSettingsDto>()))
    }
}

fun ApplicationCall.pathId(name: String = "id"): Long =
    parameters[name]?.toLongOrNull() ?: badRequest("Некорректный идентификатор", name)
