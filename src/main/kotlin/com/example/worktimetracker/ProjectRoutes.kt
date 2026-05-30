package com.example.worktimetracker

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.serialization.Serializable

@Serializable
data class CreateProjectRequest(
    val userId: Long,
    val name: String,
    val description: String
)

@Serializable
data class ProjectResponse(
    val id: Long,
    val userId: Long,
    val name: String,
    val description: String?,
    val createdAt: String? = null
)

fun Route.projectRoutes() {
    get("/projects") {
        val userId = call.request.queryParameters["userId"]?.toLongOrNull()

        if (userId == null) {
            call.respond(HttpStatusCode.BadRequest, "userId is required")
            return@get
        }

        val projects = mutableListOf<ProjectResponse>()

        Database.getConnection().use { connection ->
            val sql = """
                SELECT id, user_id, name, description, created_at
                FROM projects
                WHERE user_id = ?
                ORDER BY created_at DESC
            """.trimIndent()

            connection.prepareStatement(sql).use { statement ->
                statement.setLong(1, userId)

                val resultSet = statement.executeQuery()

                while (resultSet.next()) {
                    projects.add(
                        ProjectResponse(
                            id = resultSet.getLong("id"),
                            userId = resultSet.getLong("user_id"),
                            name = resultSet.getString("name"),
                            description = resultSet.getString("description"),
                            createdAt = resultSet.getString("created_at")
                        )
                    )
                }
            }
        }

        call.respond(HttpStatusCode.OK, projects)
    }

    post("/projects") {
        val request = call.receive<CreateProjectRequest>()

        Database.getConnection().use { connection ->
            val sql = """
                INSERT INTO projects (user_id, name, description)
                VALUES (?, ?, ?)
            """.trimIndent()

            connection.prepareStatement(sql).use { statement ->
                statement.setLong(1, request.userId)
                statement.setString(2, request.name)
                statement.setString(3, request.description)
                statement.executeUpdate()
            }
        }

        call.respond(HttpStatusCode.Created, "Project created")
    }
}