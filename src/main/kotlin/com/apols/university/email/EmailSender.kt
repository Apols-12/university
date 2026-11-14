package com.apols.university.email

interface EmailSender {
    fun send(toEmail: String, subject: String, htmlBody: String)
}
