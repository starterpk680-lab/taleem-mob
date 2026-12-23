package store.taleemerp.app.ui.school

import androidx.compose.runtime.Immutable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TravelExplore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import store.taleemerp.core.data.SessionRepository
import store.taleemerp.core.designsystem.EmptyState
import store.taleemerp.core.designsystem.ErrorNote
import store.taleemerp.core.designsystem.SchoolLogo
import store.taleemerp.core.designsystem.Skeleton
import store.taleemerp.core.network.School

@Immutable
data class FindSchoolState(
    val query: String = "",
    val loading: Boolean = false,
    val results: List<School> = emptyList(),
    val searched: Boolean = false,
    val error: String? = null,
)

class FindSchoolViewModel(private val session: SessionRepository) : ViewModel() {
    val state = MutableStateFlow(FindSchoolState())
    private var job: Job? = null

    fun onQuery(q: String) {
        state.update { it.copy(query = q, error = null) }
        job?.cancel()
        if (q.trim().length < 2) {
            state.update { it.copy(results = emptyList(), loading = false, searched = false) }
            return
        }
        // Wait until typing pauses: one request instead of one per letter (saves data on 2G).
        job = viewModelScope.launch {
            delay(350)
            state.update { it.copy(loading = true) }
            session.searchSchools(q.trim())
                .onSuccess { list -> state.update { it.copy(loading = false, results = list, searched = true) } }
                .onFailure { e -> state.update { it.copy(loading = false, error = e.message) } }
        }
    }

    /** Opens a school directly from a school's link (taleemerp://school/<slug>). */
    fun openSlug(slug: String, onFound: (School) -> Unit) {
        viewModelScope.launch {
            state.update { it.copy(loading = true) }
            session.school(slug)
                .onSuccess { state.update { s -> s.copy(loading = false) }; onFound(it) }
                .onFailure { e -> state.update { it.copy(loading = false, error = e.message) } }
        }
    }
}

@Composable
fun FindSchoolScreen(vm: FindSchoolViewModel, initialSlug: String?, onPick: (School) -> Unit) {
    val s by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(initialSlug) { initialSlug?.let { vm.openSlug(it, onPick) } }
    FindSchoolContent(s, vm::onQuery, onPick)
}

@Composable
fun FindSchoolContent(s: FindSchoolState, onQuery: (String) -> Unit, onPick: (School) -> Unit) {
    Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(28.dp))
            Text("Welcome to TaleemERP", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(6.dp))
            Text("Find your school or academy to sign in.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = s.query,
                onValueChange = onQuery,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("School name or city") },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
                trailingIcon = {
                    if (s.query.isNotEmpty()) IconButton(onClick = { onQuery("") }) { Icon(Icons.Outlined.Close, "Clear") }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                shape = MaterialTheme.shapes.medium,
            )
            Spacer(Modifier.height(16.dp))
            s.error?.let { ErrorNote(it); Spacer(Modifier.height(12.dp)) }

            when {
                s.loading && s.results.isEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(4) { Skeleton(Modifier.fillMaxWidth().height(68.dp)) }
                }
                s.results.isNotEmpty() -> LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(s.results, key = { it.slug }) { school ->
                        SchoolRow(school) { onPick(school) }
                    }
                }
                s.searched -> EmptyState(Icons.Outlined.TravelExplore, "No school found", "Check the spelling, or ask your school office for their TaleemERP link.")
                else -> Text(
                    "Tip: your school can also send you a link that opens the app with the school already chosen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SchoolRow(school: School, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SchoolLogo(school.name, school.logoUrl)
            Column(Modifier.weight(1f)) {
                Text(school.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                listOfNotNull(school.city, school.type?.replaceFirstChar { it.uppercase() }).joinToString(" · ").takeIf { it.isNotEmpty() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        }
    }
}
