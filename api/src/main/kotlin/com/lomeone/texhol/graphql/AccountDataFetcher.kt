package com.lomeone.texhol.graphql

import com.lomeone.generated.types.Account
import com.lomeone.generated.types.CreateStaffAccountInput
import com.lomeone.generated.types.LoginInput
import com.lomeone.generated.types.LoginPayload
import com.lomeone.generated.types.Role
import com.lomeone.generated.types.SetAccountActiveInput
import com.lomeone.generated.types.Store
import com.lomeone.texhol.account.entity.AccountRole
import com.lomeone.texhol.account.service.CreateAccount
import com.lomeone.texhol.account.service.CreateAccountCommand
import com.lomeone.texhol.account.service.GetAccounts
import com.lomeone.texhol.account.service.Login
import com.lomeone.texhol.account.service.LoginCommand
import com.lomeone.texhol.account.service.LoginResult
import com.lomeone.texhol.account.service.Logout
import com.lomeone.texhol.account.service.SetAccountActive
import com.lomeone.texhol.account.service.SetAccountActiveCommand
import com.lomeone.texhol.common.TexholErrorCode
import com.lomeone.texhol.common.TexholException
import com.lomeone.texhol.security.clearSession
import com.lomeone.texhol.security.issueSession
import com.lomeone.texhol.security.principal
import com.lomeone.texhol.security.token
import com.netflix.graphql.dgs.DgsComponent
import com.netflix.graphql.dgs.DgsMutation
import com.netflix.graphql.dgs.DgsQuery
import com.netflix.graphql.dgs.InputArgument
import graphql.schema.DataFetchingEnvironment

@DgsComponent
class AccountDataFetcher(
    private val login: Login,
    private val logout: Logout,
    private val getAccounts: GetAccounts,
    private val createAccount: CreateAccount,
    private val setAccountActive: SetAccountActive
) {
    @DgsQuery
    fun me(environment: DataFetchingEnvironment): Account =
        getAccounts.byId(environment.principal.accountId).toGraphQL()

    @DgsQuery
    fun accounts(environment: DataFetchingEnvironment): List<Account> =
        getAccounts.byStore(environment.principal.storeId).map { it.toGraphQL() }

    @DgsMutation
    fun login(@InputArgument input: LoginInput, environment: DataFetchingEnvironment): LoginPayload =
        when (val result = login(LoginCommand(input.loginId, input.password))) {
            is LoginResult.Success -> {
                environment.graphQlContext.issueSession(result.token)
                LoginPayload(
                    expiresAt = result.expiresAt.toGraphQL(),
                    account = getAccounts.byId(result.account.id).toGraphQL()
                )
            }
            LoginResult.Failed -> throw TexholException(TexholErrorCode.LOGIN_FAILED)
            LoginResult.Locked -> throw TexholException(TexholErrorCode.LOGIN_LOCKED)
        }

    @DgsMutation
    fun logout(environment: DataFetchingEnvironment): Boolean {
        environment.token?.let { logout(it) }
        environment.graphQlContext.clearSession()
        return true
    }

    @DgsMutation
    fun createStaffAccount(
        @InputArgument input: CreateStaffAccountInput,
        environment: DataFetchingEnvironment
    ): Account {
        val accountId = createAccount(
            CreateAccountCommand(
                storeId = environment.principal.storeId,
                loginId = input.loginId,
                name = input.name,
                password = input.password,
                role = AccountRole.STAFF
            )
        )
        return getAccounts.byId(accountId).toGraphQL()
    }

    @DgsMutation
    fun setAccountActive(
        @InputArgument input: SetAccountActiveInput,
        environment: DataFetchingEnvironment
    ): Account {
        val accountId = input.accountId.toId()
        setAccountActive(SetAccountActiveCommand(environment.principal.storeId, accountId, input.active))
        return getAccounts.byId(accountId).toGraphQL()
    }

    private fun com.lomeone.texhol.account.entity.Account.toGraphQL() = Account(
        id = id.toString(),
        loginId = loginId,
        name = name,
        role = when (role) {
            AccountRole.OWNER -> Role.OWNER
            AccountRole.STAFF -> Role.STAFF
        },
        active = active,
        store = Store(
            id = store.id.toString(),
            name = store.name,
            location = store.location,
            address = store.address,
            imageUrl = store.imageUrl
        )
    )
}
