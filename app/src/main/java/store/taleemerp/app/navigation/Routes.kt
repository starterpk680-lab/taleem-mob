package store.taleemerp.app.navigation

import kotlinx.serialization.Serializable

@Serializable
data class FindSchoolRoute(val slug: String? = null)

@Serializable
data class LoginRoute(val slug: String, val name: String, val logoUrl: String? = null)

@Serializable
data class ChangePasswordRoute(val firstTime: Boolean)

@Serializable
object HomeRoute
