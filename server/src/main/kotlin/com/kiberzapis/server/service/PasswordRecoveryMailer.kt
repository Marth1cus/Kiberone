package com.kiberzapis.server.service

import jakarta.mail.Authenticator
import jakarta.mail.Message
import jakarta.mail.PasswordAuthentication
import jakarta.mail.Session
import jakarta.mail.Transport
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.slf4j.LoggerFactory
import com.kiberzapis.server.config.AppConfig
import java.util.Properties

internal fun recoveryFromAddress(email: String, displayName: String): InternetAddress =
    if (displayName.isBlank()) {
        InternetAddress(email)
    } else {
        InternetAddress(email, displayName, Charsets.UTF_8.name())
    }

class PasswordRecoveryMailer(private val config: AppConfig) {
    private val log = LoggerFactory.getLogger(PasswordRecoveryMailer::class.java)

    suspend fun sendCode(email: String, code: String) {
        if (!config.mailEnabled) {
            log.warn("Восстановление по email недоступно: SMTP выключен. Настройте MAIL_ENABLED и SMTP_*")
            return
        }
        withContext(Dispatchers.IO) {
            val properties = Properties().apply {
                put("mail.smtp.host", config.smtpHost)
                put("mail.smtp.port", config.smtpPort.toString())
                put("mail.smtp.auth", (config.smtpUsername.isNotBlank()).toString())
                put("mail.smtp.starttls.enable", config.smtpStartTls.toString())
                put("mail.smtp.starttls.required", config.smtpStartTls.toString())
                put("mail.smtp.ssl.enable", config.smtpSsl.toString())
                put("mail.smtp.connectiontimeout", "10000")
                put("mail.smtp.timeout", "10000")
                put("mail.smtp.writetimeout", "10000")
            }
            val session = Session.getInstance(properties, object : Authenticator() {
                override fun getPasswordAuthentication(): PasswordAuthentication? =
                    if (config.smtpUsername.isBlank()) null
                    else PasswordAuthentication(config.smtpUsername, config.smtpPassword)
            })
            val message = MimeMessage(session).apply {
                setFrom(recoveryFromAddress(config.smtpFrom, config.smtpFromName))
                setRecipients(Message.RecipientType.TO, InternetAddress.parse(email))
                subject = "Код восстановления «КиберЗапись»"
                setText(
                    "Здравствуйте!\n\n" +
                        "Код для восстановления пароля: $code\n" +
                        "Он действует ${config.recoveryCodeMinutes} минут и может быть использован один раз.\n\n" +
                        "Если вы не запрашивали восстановление, просто проигнорируйте это письмо. " +
                        "Никому не сообщайте код.",
                    Charsets.UTF_8.name(),
                )
            }
            Transport.send(message)
        }
    }
}
