package com.example.worktimetracker

import io.ktor.http.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable

@Serializable
data class StatisticsResponse(
    val userId: Long,
    val todayMinutes: Int,
    val weekMinutes: Int,
    val monthMinutes: Int,
    val totalSessions: Int,
    val activeSessions: Int
)

fun Route.statisticsRoutes() {
    get("/statistics/summary") {
        val userId = call.request.queryParameters["userId"]?.toLongOrNull()

        if (userId == null) {
            call.respond(
                HttpStatusCode.BadRequest,
                mapOf("error" to "userId query parameter is required")
            )
            return@get
        }

        Database.getConnection().use { connection ->
            val sql = """
                SELECT
                    COALESCE(SUM(
                        CASE 
                            WHEN start_time::date = CURRENT_DATE 
                            THEN duration_minutes 
                            ELSE 0 
                        END
                    ), 0) AS today_minutes,

                    COALESCE(SUM(
                        CASE 
                            WHEN start_time >= date_trunc('week', NOW()) 
                            THEN duration_minutes 
                            ELSE 0 
                        END
                    ), 0) AS week_minutes,

                    COALESCE(SUM(
                        CASE 
                            WHEN start_time >= date_trunc('month', NOW()) 
                            THEN duration_minutes 
                            ELSE 0 
                        END
                    ), 0) AS month_minutes,

                    COUNT(*) AS total_sessions,

                    COUNT(*) FILTER (WHERE end_time IS NULL) AS active_sessions

                FROM work_sessions
                WHERE user_id = ?
            """.trimIndent()

            connection.prepareStatement(sql).use { statement ->
                statement.setLong(1, userId)

                val resultSet = statement.executeQuery()

                if (resultSet.next()) {
                    val response = StatisticsResponse(
                        userId = userId,
                        todayMinutes = resultSet.getInt("today_minutes"),
                        weekMinutes = resultSet.getInt("week_minutes"),
                        monthMinutes = resultSet.getInt("month_minutes"),
                        totalSessions = resultSet.getInt("total_sessions"),
                        activeSessions = resultSet.getInt("active_sessions")
                    )

                    call.respond(HttpStatusCode.OK, response)
                } else {
                    call.respond(
                        HttpStatusCode.InternalServerError,
                        mapOf("error" to "Statistics calculation failed")
                    )
                }
            }
        }
    }
}