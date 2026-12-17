package com.kiberzapis.server.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import com.kiberzapis.server.model.CreateChildRequest
import com.kiberzapis.server.model.CreateGroupRequest
import com.kiberzapis.server.model.CreateLessonRequest
import com.kiberzapis.server.model.CreateMaterialRequest
import com.kiberzapis.server.model.CreateTopicRequest
import com.kiberzapis.server.model.LessonStatus
import com.kiberzapis.server.model.Role
import com.kiberzapis.server.model.UpdateChildRequest
import com.kiberzapis.server.model.UpdateGroupRequest
import com.kiberzapis.server.model.UpdateLessonRequest
import com.kiberzapis.server.model.UpdateMaterialRequest
import com.kiberzapis.server.model.UpdateTopicRequest
import com.kiberzapis.server.service.AuthService
import com.kiberzapis.server.service.CatalogService
import com.kiberzapis.server.service.DataService
import com.kiberzapis.server.service.parseDateTime
import com.kiberzapis.server.service.parseEnum

fun Route.catalogRoutes(auth: AuthService, data: DataService, catalog: CatalogService) {
    get("/children") {
        val user = auth.requireUser(call)
        call.respond(data.children(user))
    }
    get("/children/{id}") {
        val user = auth.requireUser(call)
        call.respond(data.child(call.pathId(), user))
    }
    post("/children") {
        val user = auth.requireRole(call, Role.PARENT, Role.MANAGER)
        call.respond(HttpStatusCode.Created, catalog.createChild(user, call.receive<CreateChildRequest>()))
    }
    patch("/children/{id}") {
        val user = auth.requireRole(call, Role.PARENT, Role.MANAGER)
        call.respond(catalog.updateChild(user, call.pathId(), call.receive<UpdateChildRequest>()))
    }
    delete("/children/{id}") {
        val user = auth.requireRole(call, Role.PARENT, Role.MANAGER)
        catalog.deleteChild(user, call.pathId())
        call.respond(HttpStatusCode.NoContent)
    }
    get("/groups") { auth.requireUser(call); call.respond(data.groups()) }
    post("/groups") {
        auth.requireRole(call, Role.MANAGER)
        call.respond(HttpStatusCode.Created, catalog.createGroup(call.receive<CreateGroupRequest>()))
    }
    patch("/groups/{id}") {
        auth.requireRole(call, Role.MANAGER)
        call.respond(catalog.updateGroup(call.pathId(), call.receive<UpdateGroupRequest>()))
    }
    delete("/groups/{id}") {
        auth.requireRole(call, Role.MANAGER)
        catalog.deleteGroup(call.pathId())
        call.respond(HttpStatusCode.NoContent)
    }
    get("/teachers") { auth.requireUser(call); call.respond(data.teachers()) }
    get("/topics") { auth.requireUser(call); call.respond(data.topics()) }
    post("/topics") {
        auth.requireRole(call, Role.MANAGER)
        call.respond(HttpStatusCode.Created, catalog.createTopic(call.receive<CreateTopicRequest>()))
    }
    patch("/topics/{id}") {
        auth.requireRole(call, Role.MANAGER)
        call.respond(catalog.updateTopic(call.pathId(), call.receive<UpdateTopicRequest>()))
    }
    delete("/topics/{id}") {
        auth.requireRole(call, Role.MANAGER)
        catalog.deleteTopic(call.pathId())
        call.respond(HttpStatusCode.NoContent)
    }
    get("/lessons") {
        auth.requireUser(call)
        call.respond(data.lessons(
            from = call.request.queryParameters["from"]?.let { parseDateTime(it, "from").toInstant() },
            to = call.request.queryParameters["to"]?.let { parseDateTime(it, "to").toInstant() },
            groupId = call.request.queryParameters["groupId"]?.toLongOrNull(),
            teacherId = call.request.queryParameters["teacherId"]?.toLongOrNull(),
            status = call.request.queryParameters["status"]?.let { parseEnum<LessonStatus>(it, "status") },
        ))
    }
    get("/lessons/{id}") { auth.requireUser(call); call.respond(data.lesson(call.pathId())) }
    post("/lessons") {
        val user = auth.requireRole(call, Role.TEACHER, Role.MANAGER)
        call.respond(HttpStatusCode.Created, catalog.createLesson(user, call.receive<CreateLessonRequest>()))
    }
    patch("/lessons/{id}") {
        val user = auth.requireRole(call, Role.TEACHER, Role.MANAGER)
        call.respond(catalog.updateLesson(user, call.pathId(), call.receive<UpdateLessonRequest>()))
    }
    delete("/lessons/{id}") {
        val user = auth.requireRole(call, Role.TEACHER, Role.MANAGER)
        catalog.deleteLesson(user, call.pathId())
        call.respond(HttpStatusCode.NoContent)
    }
    get("/materials") {
        auth.requireRole(call, Role.TEACHER, Role.MANAGER)
        call.respond(data.materials())
    }
    post("/materials") {
        val user = auth.requireRole(call, Role.TEACHER, Role.MANAGER)
        call.respond(HttpStatusCode.Created, catalog.createMaterial(user, call.receive<CreateMaterialRequest>()))
    }
    patch("/materials/{id}") {
        val user = auth.requireRole(call, Role.TEACHER, Role.MANAGER)
        call.respond(catalog.updateMaterial(user, call.pathId(), call.receive<UpdateMaterialRequest>()))
    }
    delete("/materials/{id}") {
        val user = auth.requireRole(call, Role.TEACHER, Role.MANAGER)
        catalog.deleteMaterial(user, call.pathId())
        call.respond(HttpStatusCode.NoContent)
    }
}
