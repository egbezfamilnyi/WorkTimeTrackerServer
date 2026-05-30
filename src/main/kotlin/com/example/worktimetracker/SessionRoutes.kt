package com.example.worktimetracker

import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable

@Serializable
data class StartSessionRequest(
    val userId: Long,
    val projectId: Long,
    val comment: String? = null
)

@Serializable
data class WorkSessionResponse(
    val id: Long,
    val userId: Long,
    val projectId: Long,
    val projectName: String?,
    val startTime: String,
    val endTime: String?,
    val durationMinutes: Int?,
    val comment: String?
)

fun Route.sessionRoutes() {
    post("/sessions/start") {
        val request = call.receive<StartSessionRequest>()

        Database.getConnection().use { connection ->
            val sql = """
                INSERT INTO work_sessions (
                    user_id,
                    project_id,
                    start_time,
                    comment
                )
                VALUES (?, ?, NOW(), ?)
                RETURNING id, user_id, project_id, start_time, end_time, duration_minutes, comment
            """.trimIndent()

            connection.prepareStatement(sql).use { statement ->
                statement.setLong(1, request.userId)
                statement.setLong(2, request.projectId)
                statement.setString(3, request.comment)

                val resultSet = statement.executeQuery()

                if (resultSet.next()) {
                    val duration = resultSet.getInt("duration_minutes")
                    val durationMinutes = if (resultSet.wasNull()) null else duration

                    val response = WorkSessionResponse(
                        id = resultSet.getLong("id"),
                        userId = resultSet.getLong("user_id"),
                        projectId = resultSet.getLong("project_id"),
                        projectName = null,
                        startTime = resultSet.getTimestamp("start_time").toString(),
                        endTime = resultSet.getTimestamp("end_time")?.toString(),
                        durationMinutes = durationMinutes,
                        comment = resultSet.getString("comment")
                    )

                    call.respond(HttpStatusCode.Created, response)
                } else {
                    call.respond(
                        HttpStatusCode.InternalServerError,
                        mapOf("error" to "Session was not started")
                    )
                }
            }
        }
    }

    post("/sessions/{id}/stop") {
        val sessionId = call.parameters["id"]?.toLongOrNull()

        if (sessionId == null) {
            call.respond(
                HttpStatusCode.BadRequest,
                mapOf("error" to "Session id is required")
            )
            return@post
        }

        Database.getConnection().use { connection ->
            val sql = """
                UPDATE work_sessions
                SET 
                    end_time = NOW(),
                    duration_minutes = EXTRACT(EPOCH FROM (NOW() - start_time))::INTEGER / 60,
                    updated_at = NOW()
                WHERE id = ?
                RETURNING id, user_id, project_id, start_time, end_time, duration_minutes, comment
            """.trimIndent()

            connection.prepareStatement(sql).use { statement ->
                statement.setLong(1, sessionId)

                val resultSet = statement.executeQuery()

                if (resultSet.next()) {
                    val duration = resultSet.getInt("duration_minutes")
                    val durationMinutes = if (resultSet.wasNull()) null else duration

                    val response = WorkSessionResponse(
                        id = resultSet.getLong("id"),
                        userId = resultSet.getLong("user_id"),
                        projectId = resultSet.getLong("project_id"),
                        projectName = null,
                        startTime = resultSet.getTimestamp("start_time").toString(),
                        endTime = resultSet.getTimestamp("end_time")?.toString(),
                        durationMinutes = durationMinutes,
                        comment = resultSet.getString("comment")
                    )

                    call.respond(HttpStatusCode.OK, response)
                } else {
                    call.respond(
                        HttpStatusCode.NotFound,
                        mapOf("error" to "Session not found")
                    )
                }
            }
        }
    }

    get("/sessions") {
        val userId = call.request.queryParameters["userId"]?.toLongOrNull()

        if (userId == null) {
            call.respond(
                HttpStatusCode.BadRequest,
                mapOf("error" to "userId query parameter is required")
            )
            return@get
        }

        val sessions = mutableListOf<WorkSessionResponse>()

        Database.getConnection().use { connection ->
            val sql = """
                SELECT 
                    ws.id,
                    ws.user_id,
                    ws.project_id,
                    p.name AS project_name,
                    ws.start_time,
                    ws.end_time,
                    ws.duration_minutes,
                    ws.comment
                FROM work_sessions ws
                JOIN projects p ON ws.project_id = p.id
                WHERE ws.user_id = ?
                ORDER BY ws.start_time DESC
            """.trimIndent()

            connection.prepareStatement(sql).use { statement ->
                statement.setLong(1, userId)

                val resultSet = statement.executeQuery()

                while (resultSet.next()) {
                    val duration = resultSet.getInt("duration_minutes")
                    val durationMinutes = if (resultSet.wasNull()) null else duration

                    sessions.add(
                        WorkSessionResponse(
                            id = resultSet.getLong("id"),
                            userId = resultSet.getLong("user_id"),
                            projectId = resultSet.getLong("project_id"),
                            projectName = resultSet.getString("project_name"),
                            startTime = resultSet.getTimestamp("start_time").toString(),
                            endTime = resultSet.getTimestamp("end_time")?.toString(),
                            durationMinutes = durationMinutes,
                            comment = resultSet.getString("comment")
                        )
                    )
                }
            }
        }

        call.respond(HttpStatusCode.OK, sessions)
    }
}