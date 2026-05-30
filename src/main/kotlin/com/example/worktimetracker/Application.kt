package com.example.worktimetracker

import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun main() {
    embeddedServer(Netty, port = 8080, host = "0.0.0.0") {
        configureSerialization()
        configureRouting()
    }.start(wait = true)
}

fun Application.configureSerialization() {
    install(ContentNegotiation) {
        json()
    }
}

fun Application.configureRouting() {
    routing {
        get("/") {
            call.respondText("Work Time Tracker Server is running")
        }

        get("/health") {
            call.respondText("OK")
        }

        get("/db-check") {
            Database.getConnection().use { connection ->
                connection.createStatement().use { statement ->
                    val resultSet = statement.executeQuery("SELECT 1")

                    if (resultSet.next()) {
                        call.respondText("Database connection is OK")
                    } else {
                        call.respondText("Database connection failed")
                    }
                }
            }
        }

        userRoutes()
        projectRoutes()
        sessionRoutes()
        statisticsRoutes()
    }
}