package store.taleemerp.app.navigation

import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.coroutines.launch
import store.taleemerp.app.AppContainer
import store.taleemerp.app.ui.home.HomeShell
import store.taleemerp.app.ui.home.HomeViewModel
import store.taleemerp.app.ui.login.LoginScreen
import store.taleemerp.app.ui.login.LoginViewModel
import store.taleemerp.app.ui.notifications.NotificationsViewModel
import store.taleemerp.app.ui.parent.ParentViewModel
import store.taleemerp.app.ui.password.ChangePasswordScreen
import store.taleemerp.app.ui.password.ChangePasswordViewModel
import store.taleemerp.core.designsystem.Motion
import store.taleemerp.core.network.School

private fun NavHostController.goHomeFresh() = navigate(HomeRoute) { popUpTo(0) { inclusive = true }; launchSingleTop = true }
private fun NavHostController.goLoginFresh() = navigate(LoginRoute()) { popUpTo(0) { inclusive = true } }

@Composable
fun AppNavHost(container: AppContainer, startSignedIn: Boolean, deepLinkSlug: String?, onDeepLinkHandled: () -> Unit) {
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    val me by container.session.me.collectAsStateWithLifecycle()

    // A school's link while the app is open: sign-in with that school filled in.
    LaunchedEffect(deepLinkSlug) {
        deepLinkSlug?.let { nav.navigate(LoginRoute(slug = it)); onDeepLinkHandled() }
    }
    // The server no longer accepts this phone's sign-in (password changed, signed out from the website…).
    LaunchedEffect(Unit) {
        container.signedOut.collect {
            container.session.forgetActive()
            if (container.accounts.active() != null) nav.goHomeFresh() else nav.goLoginFresh()
        }
    }
    // First sign-in with a password from the school: choose a new one first.
    LaunchedEffect(me?.user?.mustChangePassword) {
        if (me?.user?.mustChangePassword == true && nav.currentDestination?.route?.contains("ChangePasswordRoute") != true) {
            nav.navigate(ChangePasswordRoute(firstTime = true)) { popUpTo(0) { inclusive = true } }
        }
    }

    NavHost(
        navController = nav,
        startDestination = if (startSignedIn) HomeRoute else LoginRoute(),
        enterTransition = { slideInHorizontally(Motion.push()) { it } },
        exitTransition = { slideOutHorizontally(Motion.push()) { -(it * Motion.UNDER).toInt() } },
        popEnterTransition = { slideInHorizontally(Motion.pop()) { -(it * Motion.UNDER).toInt() } },
        popExitTransition = { slideOutHorizontally(Motion.pop()) { it } },
    ) {
        composable<LoginRoute> { entry ->
            val r = entry.toRoute<LoginRoute>()
            val school = r.slug?.let { School(slug = it, name = r.name, logoUrl = r.logoUrl) }
            val vm = viewModel { LoginViewModel(container.session, container.writer, school) }
            // Adding another school: back to the app without signing in.
            val back = remember(entry) { if (nav.previousBackStackEntry != null) ({ nav.popBackStack(); Unit }) else null }
            LoginScreen(vm, back) { mustChange ->
                if (mustChange) nav.navigate(ChangePasswordRoute(firstTime = true)) { popUpTo(0) { inclusive = true } } else nav.goHomeFresh()
            }
        }
        composable<ChangePasswordRoute> { entry ->
            val r = entry.toRoute<ChangePasswordRoute>()
            val vm = viewModel { ChangePasswordViewModel(container.session) }
            ChangePasswordScreen(
                vm,
                firstTime = r.firstTime,
                onDone = { if (r.firstTime) nav.goHomeFresh() else nav.popBackStack() },
                onCancel = if (r.firstTime) {
                    {
                        scope.launch {
                            container.session.signOut()
                            if (container.accounts.active() != null) nav.goHomeFresh() else nav.goLoginFresh()
                        }
                        Unit
                    }
                } else {
                    { nav.popBackStack() }
                },
            )
        }
        composable<HomeRoute> {
            val vm = viewModel { HomeViewModel(container.session, container.accounts, container.network) }
            val parentVm = viewModel { ParentViewModel(container.session, container.accounts, container.portal, container.attachments, container.drafts, container.uploader, container.handInFiles, container.saver) }
            HomeShell(
                vm,
                parentVm,
                onAddSchool = { nav.navigate(LoginRoute()) },
                onChangePassword = { nav.navigate(ChangePasswordRoute(firstTime = false)) },
                onSignedOut = { another -> if (another) nav.goHomeFresh() else nav.goLoginFresh() },
                // Another school: everything that is open or typed belongs to the old one, so the app starts afresh.
                onSwitched = { nav.goHomeFresh() },
                notifVm = viewModel { NotificationsViewModel(container.session, container.portal, container.api, container.push, container.pushArrived) },
                openRequests = container.openRequests,
                teacherVm = viewModel { store.taleemerp.app.ui.teacher.TeacherViewModel(container.teacher, container.attachments, container.teacherFiles, container.saver) },
                adminVm = viewModel { store.taleemerp.app.ui.admin.AdminViewModel(container.admin, container.attachments, container.saver, container.teacherFiles, container.writer) },
                saver = container.saver,
                officeVm = viewModel { store.taleemerp.app.ui.office.OfficeViewModel(container.portal, container.writer) },
                schoolVm = viewModel { store.taleemerp.app.ui.school.SchoolViewModel(container.school, container.saver) },
                chatVm = viewModel { store.taleemerp.app.ui.chat.ChatViewModel(container.chat, container.saver) },
                outboxSent = container.outboxSent,
            )
        }
    }
}
