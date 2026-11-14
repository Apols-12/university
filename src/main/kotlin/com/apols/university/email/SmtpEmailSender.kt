package com.apols.university.email

import com.apols.university.config.AppProperties
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.util.Properties
import javax.mail.Authenticator
import javax.mail.Message
import javax.mail.PasswordAuthentication
import javax.mail.Session
import javax.mail.Transport
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage

@Service
class SmtpEmailSender(
    private val properties: AppProperties
) : EmailSender {
    private val log = LoggerFactory.getLogger(javaClass)
    private var session: Session
    private var from: String

    init {
        val props = Properties().apply {
            put("mail.smtp.host", properties.mail.host)
            put("mail.smtp.port", properties.mail.port)
            put("mail.smtp.auth", properties.mail.auth)
            put("mail.smtp.starttls.enable", properties.mail.starttls)
        }

        val authenticator = if (properties.mail.auth.toBoolean()) {
            object : Authenticator() {
                override fun getPasswordAuthentication(): PasswordAuthentication {
                    return PasswordAuthentication(
                        properties.mail.username,
                        properties.mail.password,
                    )
                }
            }
        } else null

        session = Session.getInstance(props, authenticator)
        from = properties.mail.from
    }


    override fun send(toEmail: String, subject: String, htmlBody: String) {
        try {
            val message = MimeMessage(session).apply {
                setFrom(InternetAddress(properties.mail.from, "University PLOP"))
                setRecipients(Message.RecipientType.TO, InternetAddress.parse(toEmail))
                setSubject(subject)
                setContent(htmlBody, "text/html; charset=utf-8")
            }
            Transport.send(message)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
