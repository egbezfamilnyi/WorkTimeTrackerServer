package com.example.worktimetracker

import io.ktor.http.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable

@Serializable
data class SyncUserRequest(
    val firebaseUid: String,
    val name: String,
    val email: String
)

@Serializable
data class UserResponse(
    val id: Long,
    val firebaseUid: String,
    val name: String,
    val email: String
)

fun Route.userRoutes() {
    post("/users/sync") {
        val request = call.receive<SyncUserRequest>()

        Database.getConnection().use { connection ->
            val sql = """
                INSERT INTO app_users (firebase_uid, name, email)
                VALUES (?, ?, ?)
                ON CONFLICT (firebase_uid)
                DO UPDATE SET
                    name = EXCLUDED.name,
                    email = EXCLUDED.email
                RETURNING id, firebase_uid, name, email
            """.trimIndent()

            connection.prepareStatement(sql).use { statement ->
                statement.setString(1, request.firebaseUid)
                statement.setString(2, request.name)
                statement.setString(3, request.email)

                val resultSet = statement.executeQuery()

                if (resultSet.next()) {
                    val response = UserResponse(
                        id = resultSet.getLong("id"),
                        firebaseUid = resultSet.getString("firebase_uid"),
                        name = resultSet.getString("name"),
                        email = resultSet.getString("email")
                    )

                    call.respond(HttpStatusCode.OK, response)
                } else {
                    call.respond(
                        HttpStatusCode.InternalServerError,
                        mapOf("error" to "User was not saved")
                    )
                }
            }
        }
    }
}