package com.apols.university.author

import com.apols.university.author.dto.AuthorApplication
import com.apols.university.author.dto.PageResult
import com.apols.university.author.dto.toAuthorApplication
import com.apols.university.user.UserTable
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.springframework.stereotype.Repository
import java.util.UUID


interface AuthorApplicationRepository {

    fun save(
        application: AuthorApplication
    )

    fun update(
        application: AuthorApplication
    ): Boolean

    fun findById(
        id: UUID
    ): AuthorApplication?

    fun findByIdForUpdate(
        id: UUID
    ): AuthorApplication?

    fun existsByUserIdAndStatus(
        userId: UUID,
        status: AuthorApplicationStatus
    ): Boolean

    fun findFirstByUserIdOrderByCreatedAtDesc(
        userId: UUID
    ): AuthorApplication?

    fun findByStatus(
        status: AuthorApplicationStatus,
        page: Int,
        size: Int
    ): PageResult<AuthorApplication>
}

@Repository
class AuthorApplicationRepositoryImpl :
    AuthorApplicationRepository {

    override fun save(
        application: AuthorApplication
    ): Unit = transaction {

        AuthorApplicationTable.insert { t ->

            t[userId] = EntityID(
                application.userId,
                UserTable
            )

            t[status] = application.status

            t[university] = application.university

            t[department] = application.department

            t[motivation] = application.motivation

            t[reviewedBy] =
                application.reviewedBy?.let {
                    EntityID(it, UserTable)
                }

            t[reviewedAt] =
                application.reviewedAt

            t[rejectionReason] =
                application.rejectionReason

            t[createdAt] =
                application.createdAt

            t[version] =
                application.version
        }
    }

    override fun update(
        application: AuthorApplication
    ): Boolean =
        transaction {

            AuthorApplicationTable.update(
                where = {
                    (AuthorApplicationTable.id eq application.id) and
                            (AuthorApplicationTable.version eq application.version)
                }
            ) {

                it[status] = application.status

                it[reviewedBy] =
                    application.reviewedBy?.let { id ->
                        EntityID(id, UserTable)
                    }

                it[reviewedAt] =
                    application.reviewedAt

                it[rejectionReason] =
                    application.rejectionReason

                it[version] =
                    application.version + 1
            } == 1
        }

    override fun findById(
        id: UUID
    ): AuthorApplication? =
        transaction {

            AuthorApplicationTable
                .selectAll()
                .where {
                    AuthorApplicationTable.id eq id
                }
                .singleOrNull()
                ?.toAuthorApplication()
        }

    override fun findByIdForUpdate(
        id: UUID
    ): AuthorApplication? =
        transaction {

            AuthorApplicationTable
                .selectAll()
                .where {
                    AuthorApplicationTable.id eq id
                }
                .forUpdate()
                .singleOrNull()
                ?.toAuthorApplication()
        }

    override fun existsByUserIdAndStatus(
        userId: UUID,
        status: AuthorApplicationStatus
    ): Boolean =
        transaction {

            AuthorApplicationTable
                .selectAll()
                .where {
                    (AuthorApplicationTable.userId eq userId) and
                            (AuthorApplicationTable.status eq status)
                }
                .limit(1)
                .any()
        }

    override fun findFirstByUserIdOrderByCreatedAtDesc(
        userId: UUID
    ): AuthorApplication? =
        transaction {

            AuthorApplicationTable
                .selectAll()
                .where {
                    AuthorApplicationTable.userId eq userId
                }
                .orderBy(
                    AuthorApplicationTable.createdAt,
                    SortOrder.DESC
                )
                .limit(1)
                .singleOrNull()
                ?.toAuthorApplication()
        }

    override fun findByStatus(
        status: AuthorApplicationStatus,
        page: Int,
        size: Int
    ): PageResult<AuthorApplication> =
        transaction {
            val total =
                AuthorApplicationTable
                    .selectAll()
                    .where {
                        AuthorApplicationTable.status eq status
                    }
                    .count()

            val applications =
                AuthorApplicationTable
                    .selectAll()
                    .where {
                        AuthorApplicationTable.status eq status
                    }
                    .orderBy(
                        AuthorApplicationTable.createdAt,
                        SortOrder.DESC
                    )
                    .limit(size)
                    .offset(
                        (page * size).toLong()
                    )
                    .map {
                        it.toAuthorApplication()
                    }

            PageResult(
                content = applications,
                page = page,
                size = size,
                totalElements = total
            )
        }
}
