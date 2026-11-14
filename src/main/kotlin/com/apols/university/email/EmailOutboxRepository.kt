package com.apols.university.email

import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.plus
import org.jetbrains.exposed.v1.core.vendors.ForUpdateOption
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.springframework.stereotype.Repository
import java.time.Instant
import java.util.UUID

interface EmailOutboxRepository {

    fun save(
        email: EmailOutbox
    )

    fun update(
        email: EmailOutbox
    ): Boolean

    fun findById(
        id: UUID
    ): EmailOutbox?

    fun findDueForUpdate(
        status: EmailStatus,
        now: Instant,
        limit: Int,
    ): List<EmailOutbox>

    fun resetStuck(
        sending: EmailStatus,
        pending: EmailStatus,
        cutoff: Instant,
        now: Instant,
    ): Int

    fun markSending(
        id: UUID,
        now: Instant,
    ): Int

    fun markSent(
        id: UUID,
        now: Instant,
    ): Int

    fun markFailed(
        id: UUID,
        error: String,
        nextAttempt: Instant,
        now: Instant
    ): Int
}

@Repository
class EmailOutboxRepositoryImpl : EmailOutboxRepository {
    override fun save(
        email: EmailOutbox
    ): Unit = transaction {

        EmailOutBoxTable.insert {
            it[toMail] = email.toMail
            it[subject] = email.subject
            it[template] = email.template
            it[variables] = email.variables
            it[status] = email.status
            it[attempts] = email.attempts
            it[lastError] = email.lastError
            it[nextAttemptAt] = email.nextAttemptAt
            it[sentAt] = email.sentAt
            it[createdAt] = email.createdAt
            it[updatedAt] = email.updatedAt
        }
    }

    override fun update(
        email: EmailOutbox
    ): Boolean = transaction {
        EmailOutBoxTable.update(
            where = {
                (EmailOutBoxTable.id eq email.id) and
                        (EmailOutBoxTable.version eq email.version)
                }
            ) {
                it[status] = email.status
                it[attempts] = email.attempts
                it[lastError] = email.lastError
                it[nextAttemptAt] = email.nextAttemptAt
                it[sentAt] = email.sentAt
                it[updatedAt] = email.updatedAt
                it[version] = email.version + 1
            } == 1
    }

    override fun findById(
        id: UUID
    ): EmailOutbox? = transaction {
        EmailOutBoxTable.selectAll()
            .where {
                EmailOutBoxTable.id eq id
            }
            .singleOrNull()
            ?.toEmailOutbox()
    }

    override fun findDueForUpdate(
        status: EmailStatus,
        now: Instant,
        limit: Int,
    ): List<EmailOutbox> = transaction {
        EmailOutBoxTable
            .selectAll()
            .where {
                (EmailOutBoxTable.status eq status) and
                        (EmailOutBoxTable.nextAttemptAt lessEq now)
            }.orderBy(
                EmailOutBoxTable.createdAt,
                SortOrder.ASC
            )
            .limit(limit)
            .forUpdate(ForUpdateOption.ForUpdate)
            .map {
                it.toEmailOutbox()
            }
        }
    override fun resetStuck(
        sending: EmailStatus,
        pending: EmailStatus,
        cutoff: Instant,
        now: Instant,
    ): Int = transaction {
        EmailOutBoxTable.update(where = {
                    (EmailOutBoxTable.status eq sending) and
                            (EmailOutBoxTable.updatedAt less cutoff)
                }
        ) {
            it[status] = pending
            it[updatedAt] = now
            it.update(
                EmailOutBoxTable.version,
                EmailOutBoxTable.version + 1
            )
        }
    }

    override fun markSending(
        id: UUID,
        now: Instant,
    ): Int = transaction {
        EmailOutBoxTable.update(where = {
            (EmailOutBoxTable.id eq id) and
                    (EmailOutBoxTable.status eq EmailStatus.PENDING)
        }) {
            it[status] = EmailStatus.SENDING
            it[updatedAt] = now
            it.update(
                EmailOutBoxTable.version,
                EmailOutBoxTable.version + 1
            )
        }
    }

    override fun markSent(
        id: UUID,
        now: Instant,
    ): Int = transaction {
        EmailOutBoxTable.update(where = { EmailOutBoxTable.id eq id }
            ) {
                it[status] = EmailStatus.SENT
                it[sentAt] = now
                it[lastError] = null
                it[updatedAt] = now
                it.update(
                    EmailOutBoxTable.version,
                    EmailOutBoxTable.version + 1
                )
            }
        }

    override fun markFailed(id: UUID, error: String, nextAttempt: Instant, now: Instant): Int = transaction {
        EmailOutBoxTable.update(where = { EmailOutBoxTable.id eq id }) {
            it[status] = EmailStatus.PENDING
            it[nextAttemptAt] = nextAttempt
            it[lastError] = error.take(1000)
            it[updatedAt] = now
            it.update(
                EmailOutBoxTable.attempts,
                EmailOutBoxTable.attempts + 1
            )
            it.update(
                EmailOutBoxTable.version,
                EmailOutBoxTable.version + 1
            )
        }
    }
}