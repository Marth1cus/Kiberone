package com.kiberzapis.server.db

import org.jetbrains.exposed.sql.SqlExpressionBuilder.eq
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.insertIgnore
import org.jetbrains.exposed.sql.selectAll
import org.slf4j.LoggerFactory
import com.kiberzapis.server.config.AppConfig
import com.kiberzapis.server.model.Role
import com.kiberzapis.server.security.Passwords

class SeedData(private val db: TransactionalDatabase, private val config: AppConfig) {
    private val log = LoggerFactory.getLogger(SeedData::class.java)

    suspend fun run() = db.query {
        val managerExists = Users.selectAll().where {
            Users.role eq Role.MANAGER.name and Users.deletedAt.isNull()
        }.count() > 0
        if (!managerExists) {
            val managerId = Users.insertAndGetId {
                it[email] = config.managerEmail.trim().lowercase()
                it[phone] = config.managerPhone
                it[passwordHash] = Passwords.hash(config.managerPassword)
                it[fullName] = config.managerFullName
                it[role] = Role.MANAGER.name
            }
            NotificationSettings.insertIgnore { it[userId] = managerId }
            log.info("Создан главный менеджер: {}", config.managerEmail)
        }
    }
}
