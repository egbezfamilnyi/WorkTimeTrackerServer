package com.example.worktimetracker

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import java.sql.Connection

object Database {
    private val dataSource: HikariDataSource by lazy {
        val config = HikariConfig().apply {
            jdbcUrl = System.getenv("DB_URL")
                ?: error("DB_URL environment variable is not set")

            username = System.getenv("DB_USER")
                ?: error("DB_USER environment variable is not set")

            password = System.getenv("DB_PASSWORD")
                ?: error("DB_PASSWORD environment variable is not set")

            driverClassName = "org.postgresql.Driver"
            maximumPoolSize = 5
        }

        HikariDataSource(config)
    }

    fun getConnection(): Connection {
        return dataSource.connection
    }
}