package com.kiberzapis.server.db

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.Transaction
import org.jetbrains.exposed.sql.transactions.transaction
import com.kiberzapis.server.config.AppConfig
import javax.sql.DataSource

class DatabaseFactory(config: AppConfig) {
    private val dataSource: HikariDataSource = HikariDataSource(HikariConfig().apply {
        jdbcUrl = config.databaseUrl
        username = config.databaseUser
        password = config.databasePassword
        maximumPoolSize = 10
        minimumIdle = 1
        driverClassName = "org.postgresql.Driver"
        poolName = "kiberzapis-postgres"
    })

    val database: Database = Database.connect(dataSource)

    fun migrate() {
        Flyway.configure()
            .dataSource(dataSource)
            .locations("classpath:db/migration")
            .load()
            .migrate()
    }

    fun close() = dataSource.close()
}

suspend fun <T> TransactionalDatabase.query(block: Transaction.() -> T): T =
    withContext(Dispatchers.IO) { transaction(database) { block() } }

class TransactionalDatabase(val database: Database)
