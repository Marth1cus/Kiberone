package com.kiberzapis.server.config

import io.ktor.server.application.Application
import io.ktor.server.config.ApplicationConfig
import java.time.ZoneId

data class AppConfig(
    val databaseUrl: String,
    val databaseUser: String,
    val databasePassword: String,
    val jwtSecret: String,
    val jwtIssuer: String,
    val jwtAudience: String,
    val accessMinutes: Long,
    val refreshDays: Long,
    val managerEmail: String,
    val managerPhone: String,
    val managerPassword: String,
    val managerFullName: String,
    val timeZone: ZoneId,
    val pushEnabled: Boolean,
    val pushProjectId: String,
    val pushServiceToken: String,
    val pushBaseUrl: String,
    val recoveryCodeMinutes: Long,
    val recoveryTokenMinutes: Long,
    val mailEnabled: Boolean,
    val smtpHost: String,
    val smtpPort: Int,
    val smtpUsername: String,
    val smtpPassword: String,
    val smtpFrom: String,
    val smtpFromName: String,
    val smtpStartTls: Boolean,
    val smtpSsl: Boolean,
) {
    init {
        require(jwtSecret.length >= 32) { "JWT_SECRET должен содержать не менее 32 символов" }
        require(managerPassword.length >= 8) { "MANAGER_INITIAL_PASSWORD должен содержать не менее 8 символов" }
        require(!pushEnabled || (pushProjectId.isNotBlank() && pushServiceToken.isNotBlank())) {
            "При RUSTORE_PUSH_ENABLED=true задайте RUSTORE_PROJECT_ID и RUSTORE_SERVICE_TOKEN"
        }
        require(recoveryCodeMinutes in 5..15 && recoveryTokenMinutes in 5..15) {
            "Сроки восстановления должны быть от 5 до 15 минут"
        }
        require(!mailEnabled || (smtpHost.isNotBlank() && smtpFrom.isNotBlank() && smtpPort in 1..65535)) {
            "При MAIL_ENABLED=true задайте SMTP_HOST, SMTP_PORT и SMTP_FROM"
        }
    }

    companion object {
        fun from(config: ApplicationConfig): AppConfig = AppConfig(
            databaseUrl = config.string("database.url"),
            databaseUser = config.string("database.user"),
            databasePassword = config.string("database.password"),
            jwtSecret = config.string("security.jwtSecret"),
            jwtIssuer = config.string("security.jwtIssuer"),
            jwtAudience = config.string("security.jwtAudience"),
            accessMinutes = config.long("security.accessMinutes"),
            refreshDays = config.long("security.refreshDays"),
            managerEmail = config.string("manager.email"),
            managerPhone = config.string("manager.phone"),
            managerPassword = config.string("manager.password"),
            managerFullName = config.string("manager.fullName"),
            timeZone = ZoneId.of(config.string("server.timeZone")),
            pushEnabled = config.boolean("push.enabled"),
            pushProjectId = config.string("push.projectId"),
            pushServiceToken = config.string("push.serviceToken"),
            pushBaseUrl = config.string("push.baseUrl"),
            recoveryCodeMinutes = config.long("recovery.codeMinutes"),
            recoveryTokenMinutes = config.long("recovery.tokenMinutes"),
            mailEnabled = config.boolean("mail.enabled"),
            smtpHost = config.string("mail.host"),
            smtpPort = config.string("mail.port").toInt(),
            smtpUsername = config.string("mail.username"),
            smtpPassword = config.string("mail.password"),
            smtpFrom = config.string("mail.from"),
            smtpFromName = config.string("mail.fromName"),
            smtpStartTls = config.boolean("mail.startTls"),
            smtpSsl = config.boolean("mail.ssl"),
        )
    }
}

fun Application.appConfig(): AppConfig = AppConfig.from(environment.config)

private fun ApplicationConfig.string(path: String): String = property(path).getString()
private fun ApplicationConfig.long(path: String): Long = property(path).getString().toLong()
private fun ApplicationConfig.boolean(path: String): Boolean = property(path).getString().toBooleanStrict()
