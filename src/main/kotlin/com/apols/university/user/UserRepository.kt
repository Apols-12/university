package com.apols.university.user

import com.apols.university.user.dto.Page
import com.apols.university.user.dto.User
import com.apols.university.user.dto.toUser
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.upsert
import org.springframework.stereotype.Repository
import java.util.UUID

interface UserRepository {
    fun save(user: User): User
    fun update(user: User): User
    fun delete(id: UUID)
    fun findByEmailIgnoreCase(email: String): User?
    fun existsByEmailIgnoreCase(email: String): Boolean
    fun findById(id: UUID): User?
    fun findByIdForUpdate(id: UUID): User?
    fun countByRole(role: Role): Long
    fun countByStatus(status: UserStatus): Long
    fun search(
        q: String?,
        role: Role?,
        status: UserStatus?,
        page: Int,
        size: Int,
    ): Page<User>

    fun searchCount(
        q: String?,
        role: Role?,
        status: UserStatus?,
    ): Long

    fun count(): Long
}

@Repository
class UserRepositoryImpl : UserRepository {
    private fun buildSearchCriteria(
        q: String?,
        role: Role?,
        status: UserStatus?,
    ): Op<Boolean> {

        var condition: Op<Boolean> = Op.TRUE

        if (!q.isNullOrBlank()) {
            val pattern = "%${q.lowercase()}%"

            condition = condition and (
                    UserTable.email.lowerCase().like(pattern) or
                            UserTable.fullName.lowerCase().like(pattern)
                    )
        }

        role?.let {
            condition = condition and (UserTable.role eq it)
        }

        status?.let {
            condition = condition and (UserTable.status eq it)
        }

        return condition
    }

    override fun count() = transaction {
        UserTable.selectAll().count()
    }

    override fun update(user: User) =transaction {
        UserTable.update({ UserTable.id eq user.id }) {
            it[email] = user.email
            it[fullName] = user.fullName
            it[passwordHash] = user.passwordHash
            it[role] = user.role
            it[status] = user.status
            it[emailVerified] = user.emailVerified
            it[phone] = user.phone
            it[university] = user.university
            it[faculty] = user.faculty
            it[department] = user.department
            it[level] = user.level
            it[bio] = user.bio
            it[avatarUrl] = user.avatarUrl
            it[emailVerifiedAt] = user.emailVerifiedAt
            it[pending_email] = user.pendingEmail
            it[failedLoginAttempts] = user.failedLoginAttempts
            it[lockedUntil] = user.lockedUntil
            it[lastLoginAt] = user.lastLoginAt
            it[createdAt] = user.createdAt
            it[version] = user.version
        }

        UserTable.selectAll().where {
            UserTable.id eq user.id
        }.single().toUser()
    }

    override fun save(user: User) = transaction {
        val id = UserTable.insert {
            it[email] = user.email
            it[fullName] = user.fullName
            it[passwordHash] = user.passwordHash
            it[role] = user.role
            it[status] = user.status
            it[emailVerified] = user.emailVerified
            it[phone] = user.phone
            it[university] = user.university
            it[faculty] = user.faculty
            it[department] = user.department
            it[level] = user.level
            it[bio] = user.bio
            it[avatarUrl] = user.avatarUrl
            it[emailVerifiedAt] = user.emailVerifiedAt
            it[pending_email] = user.pendingEmail
            it[failedLoginAttempts] = user.failedLoginAttempts
            it[lockedUntil] = user.lockedUntil
            it[lastLoginAt] = user.lastLoginAt
            it[createdAt] = user.createdAt
            it[version] = user.version
        }[UserTable.id].value

        UserTable.selectAll().where {
            UserTable.id eq id
        }.single().toUser()
    }

    override fun findById(id: UUID): User? = transaction{
        UserTable.selectAll().where { UserTable.id eq id }.map { it.toUser() }.firstOrNull()
    }

    override fun delete(id: UUID) {}

    override fun findByEmailIgnoreCase(
        email: String
    ): User? = transaction {

        UserTable
            .selectAll()
            .where {
                UserTable.email.lowerCase() eq email.lowercase()
            }
            .singleOrNull()
            ?.toUser()
    }

    override fun existsByEmailIgnoreCase(
        email: String
    ): Boolean = transaction {
        UserTable
            .selectAll()
            .where {
                UserTable.email.lowerCase() eq email.lowercase()
            }
            .limit(1)
            .any()
    }

    override fun findByIdForUpdate(
        id: UUID
    ): User? = transaction {

        UserTable
            .selectAll()
            .where {
                UserTable.id eq id
            }
            .forUpdate()
            .singleOrNull()
            ?.toUser()
    }

    override fun countByRole(
        role: Role
    ): Long = transaction {

        UserTable
            .selectAll()
            .where { UserTable.role eq role }
            .count()
    }

    override fun countByStatus(
        status: UserStatus
    ): Long = transaction {

        UserTable
            .selectAll()
            .where { UserTable.status eq status }
            .count()
    }

    override fun searchCount(
        q: String?,
        role: Role?,
        status: UserStatus?,
    ): Long = transaction {
        UserTable
            .selectAll()
            .where {
                buildSearchCriteria(
                    q,
                    role,
                    status,
                )
            }
            .count()
    }

    override fun search(
        q: String?,
        role: Role?,
        status: UserStatus?,
        page: Int,
        size: Int,
    ): Page<User> = transaction {

        val criteria = buildSearchCriteria(
            q = q,
            role = role,
            status = status,
        )

        val users = UserTable
            .selectAll()
            .where { criteria }
            .limit(size)
            .offset((page * size).toLong())
            .map { it.toUser() }

        val total = searchCount(
            q,
            role,
            status,
        )

        Page(
            content = users,
            page = page,
            size = size,
            totalElements = total,
        )
    }
}
