package store.taleemerp.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import store.taleemerp.app.navigation.NavItem
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.InitialsAvatar
import store.taleemerp.core.designsystem.LocalTaleemColors
import store.taleemerp.core.designsystem.SchoolLogo
import store.taleemerp.core.designsystem.Skeleton
import store.taleemerp.core.network.Child
import store.taleemerp.core.network.Me
import java.util.Calendar
import java.util.TimeZone

private fun greeting(zone: String): String {
    // java.util.Calendar works on every Android version (java.time needs Android 8+).
    val h = Calendar.getInstance(TimeZone.getTimeZone(zone)).get(Calendar.HOUR_OF_DAY)
    return when {
        h < 12 -> "Good morning"
        h < 17 -> "Good afternoon"
        else -> "Good evening"
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(vm: HomeViewModel, items: List<NavItem>, wide: Boolean, onOpen: (String) -> Unit) {
    val me by vm.me.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    HomeContent(me, ui, items, wide, vm::refresh, onOpen) { vm.openOnWebsite("", websiteUrl(me?.school?.websiteUrl, "")) { openUrl(context, it) } }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeContent(me: Me?, ui: HomeUi, items: List<NavItem>, wide: Boolean, onRefresh: () -> Unit, onOpen: (String) -> Unit, onOpenWebsite: () -> Unit) {
    PullToRefreshBox(isRefreshing = ui.refreshing && me != null, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 900.dp).fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                val m = me
                if (m == null) {
                    // First open after sign-in: nothing saved yet.
                    Skeleton(Modifier.fillMaxWidth().height(150.dp))
                    Skeleton(Modifier.fillMaxWidth().height(90.dp))
                    Skeleton(Modifier.fillMaxWidth().height(90.dp))
                    ui.error?.let { ErrorNote(it) }
                    return@Column
                }
                Hero(m)
                ui.blocked?.let { Notice(it, warning = true) }
                SubscriptionNotice(m)
                ui.error?.let { ErrorNote(it) }

                if (m.user.userType == "parent" || m.user.userType == "student") {
                    Text(if (m.user.userType == "parent") "Your children" else "My profile", style = MaterialTheme.typography.titleLarge)
                    if (m.children.isEmpty()) {
                        Notice("No student is linked to this account yet. Please ask the school office to link your child.", warning = false)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), maxItemsInEachRow = if (wide) 2 else 1) {
                            m.children.forEach { ChildCard(it, Modifier.weight(1f)) }
                        }
                    }
                }

                // App screens only: website pages live under More.
                val shortcuts = items.filter { it.key != "home" && it.key != "profile" && it.key != "notifications" && !it.web }
                if (shortcuts.isNotEmpty()) {
                    Text("Quick access", style = MaterialTheme.typography.titleLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = if (wide) 4 else 2) {
                        shortcuts.forEach { item ->
                            Card(onClick = { onOpen(item.key) }, modifier = Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(Modifier.size(38.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                                        Icon(iconFor(item.key), null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                                    }
                                    Text(item.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.primary)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("This is the first version of the TaleemERP app. More screens arrive in each update. Everything is already available on the website with the same sign-in.", style = MaterialTheme.typography.bodyMedium)
                            OutlinedButton(onClick = onOpenWebsite) { Text("Open the website") }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun Hero(m: Me) {
    val c = LocalTaleemColors.current
    Surface(color = c.hero, contentColor = c.onHero, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.AutoAwesome, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(16.dp))
                Text(greeting(m.school.timezone), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
            }
            Text(m.user.name, style = MaterialTheme.typography.headlineMedium, color = c.onHero, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SchoolLogo(m.school.name, m.school.logoUrl, size = 28.dp)
                Text("${m.user.roleLabel} · ${m.school.name}", style = MaterialTheme.typography.bodyMedium, color = c.onHero.copy(alpha = 0.8f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun SubscriptionNotice(m: Me) {
    val s = m.subscription
    val text = when {
        s.status == "grace" -> "The school's subscription has ended. You can view information but not change it until the school renews."
        s.expiring && m.user.isOwner -> "Your plan ends in ${s.daysLeft ?: 0} day(s). Renew on the website to keep every feature."
        else -> null
    }
    text?.let { Notice(it, warning = true) }
}

@Composable
private fun Notice(text: String, warning: Boolean) {
    val c = LocalTaleemColors.current
    Surface(
        color = if (warning) c.warning.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(if (warning) Icons.Outlined.WarningAmber else Icons.Outlined.Info, null, tint = if (warning) c.warning else MaterialTheme.colorScheme.primary)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ChildCard(child: Child, modifier: Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(1.dp)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (child.photoUrl != null) {
                AsyncImage(model = child.photoUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(52.dp).clip(CircleShape))
            } else {
                InitialsAvatar(child.name, size = 52.dp)
            }
            Column(Modifier.weight(1f)) {
                Text(child.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(child.className, child.admissionNo?.let { "Adm. $it" }).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (child.status != "active") {
                    Spacer(Modifier.width(4.dp))
                    Text(child.status.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
