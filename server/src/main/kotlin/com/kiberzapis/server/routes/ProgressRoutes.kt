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
import io.ktor.server.routing.put
import com.kiberzapis.server.model.BookingRequest
import com.kiberzapis.server.model.BookingStatus
import com.kiberzapis.server.model.GradeRequest
import com.kiberzapis.server.model.ReplyRequest
import com.kiberzapis.server.model.ReviewRequest
import com.kiberzapis.server.model.Role
import com.kiberzapis.server.model.TransactionRequest
import com.kiberzapis.server.model.UpdateReviewRequest
import com.kiberzapis.server.service.AuthService
import com.kiberzapis.server.service.BookingService
import com.kiberzapis.server.service.DataService
import com.kiberzapis.server.service.ProgressService
import com.kiberzapis.server.service.parseEnum

fun Route.progressRoutes(auth: AuthService, data: DataService, bookings: BookingService, progress: ProgressService) {
    post("/bookings") {
        val user = auth.requireRole(call, Role.PARENT, Role.MANAGER)
        call.respond(HttpStatusCode.Created, bookings.book(user, call.receive<BookingRequest>()))
    }
    get("/bookings") {
        val user = auth.requireUser(call)
        call.respond(data.bookings(
            user = user,
            lessonId = call.request.queryParameters["lessonId"]?.toLongOrNull(),
            childId = call.request.queryParameters["childId"]?.toLongOrNull(),
            status = call.request.queryParameters["status"]?.let { parseEnum<BookingStatus>(it, "status") },
        ))
    }
    post("/bookings/{id}/cancel") {
        val user = auth.requireRole(call, Role.PARENT, Role.MANAGER)
        call.respond(bookings.cancel(user, call.pathId()))
    }
    put("/lessons/{lessonId}/children/{childId}/grade") {
        val user = auth.requireRole(call, Role.TEACHER, Role.MANAGER)
        call.respond(progress.upsertGrade(user, call.pathId("lessonId"), call.pathId("childId"), call.receive<GradeRequest>()))
    }
    get("/children/{id}/grades") {
        val user = auth.requireUser(call)
        call.respond(data.grades(user, call.pathId()))
    }
    post("/children/{id}/transactions") {
        val user = auth.requireRole(call, Role.TEACHER, Role.MANAGER)
        call.respond(HttpStatusCode.Created, progress.transaction(user, call.pathId(), call.receive<TransactionRequest>()))
    }
    get("/children/{id}/transactions") {
        val user = auth.requireUser(call)
        call.respond(data.transactions(user, call.pathId()))
    }
    get("/children/{id}/progress") {
        val user = auth.requireUser(call)
        call.respond(progress.progress(user, call.pathId()))
    }
    get("/reviews") {
        val user = auth.requireUser(call)
        call.respond(data.reviews(user, call.request.queryParameters["teacherId"]?.toLongOrNull()))
    }
    post("/teachers/{id}/reviews") {
        val user = auth.requireRole(call, Role.PARENT)
        call.respond(HttpStatusCode.Created, progress.createReview(user, call.pathId(), call.receive<ReviewRequest>()))
    }
    patch("/reviews/{id}") {
        val user = auth.requireRole(call, Role.PARENT, Role.MANAGER)
        call.respond(progress.updateReview(user, call.pathId(), call.receive<UpdateReviewRequest>()))
    }
    delete("/reviews/{id}") {
        val user = auth.requireRole(call, Role.PARENT, Role.MANAGER)
        progress.deleteReview(user, call.pathId())
        call.respond(HttpStatusCode.NoContent)
    }
    put("/reviews/{id}/reply") {
        val user = auth.requireRole(call, Role.TEACHER, Role.MANAGER)
        call.respond(progress.reply(user, call.pathId(), call.receive<ReplyRequest>()))
    }
    get("/sync/bootstrap") {
        val user = auth.requireUser(call)
        call.respond(data.bootstrap(user))
    }
}
