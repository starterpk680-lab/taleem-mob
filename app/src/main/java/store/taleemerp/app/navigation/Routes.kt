package store.taleemerp.app.navigation

import kotlinx.serialization.Serializable

@Serializable
data class FindSchoolRoute(val slug: String? = null)

@Serializable
/** Sign-in. No school: the server finds it from the login. A school's link fills [slug]. */
data class LoginRoute(val slug: String? = null, val name: String = "", val logoUrl: String? = null)

@Serializable
data class ChangePasswordRoute(val firstTime: Boolean)

@Serializable
object HomeRoute
