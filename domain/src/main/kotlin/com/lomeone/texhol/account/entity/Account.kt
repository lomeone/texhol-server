package com.lomeone.texhol.account.entity

import com.lomeone.common.entity.AuditEntity
import com.lomeone.texhol.store.entity.Store
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Index
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table

@Entity
@Table(
    name = "accounts",
    indexes = [
        Index(name = "idx_accounts_login_id_u1", columnList = "login_id", unique = true),
        Index(name = "idx_accounts_store_id", columnList = "store_id")
    ]
)
class Account(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "store_id", nullable = false)
    val store: Store,

    val loginId: String,

    val name: String,

    val passwordHash: String,

    @Enumerated(EnumType.STRING)
    val role: AccountRole
) : AuditEntity() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "account_id")
    val id: Long = 0L

    var active: Boolean = true
        protected set

    fun activate() {
        this.active = true
    }

    fun deactivate() {
        this.active = false
    }
}

enum class AccountRole { OWNER, STAFF }
