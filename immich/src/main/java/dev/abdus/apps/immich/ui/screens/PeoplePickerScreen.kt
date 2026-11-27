package dev.abdus.apps.immich.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import dev.abdus.apps.immich.data.ImmichPersonUiModel
import dev.abdus.apps.immich.ui.PeoplePickerUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeoplePickerScreen(
    state: PeoplePickerUiState,
    imageLoader: coil3.ImageLoader,
    onPersonClick: (String) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    var filterText by remember { mutableStateOf("") }
    val selectedPersonIds = state.config.selectedPersonIds

    val (pickedPeople, availablePeople) = remember(state.people, filterText, selectedPersonIds) {
        val filtered = if (filterText.isBlank()) state.people
        else state.people.filter { it.name.contains(filterText, ignoreCase = true) }
        val (picked, available) = filtered.partition { it.id in selectedPersonIds }
        Pair(picked.sortedBy { it.name.lowercase() }, available.sortedBy { it.name.lowercase() })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("People") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        PullToRefreshBox(
            isRefreshing = state.isLoading,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = paddingValues.calculateBottomPadding() + 16.dp)
            ) {
                item { SearchField(filterText, { filterText = it }, "Search people") }

                state.errorMessage?.let { item { ErrorText(it) } }

                item {
                    Hint(
                        if (selectedPersonIds.isEmpty()) "No people selected, so photos aren't limited by who's in them."
                        else "Photos of any selected person. Together with albums, photos come from either."
                    )
                }

                if (pickedPeople.isNotEmpty()) {
                    item { SectionHeader("Selected (${pickedPeople.size})") }
                    personItems(pickedPeople, selected = true, imageLoader, onPersonClick)
                }

                item { SectionHeader("All people (${availablePeople.size})") }
                if (availablePeople.isEmpty()) {
                    item {
                        Hint(
                            when {
                                filterText.isNotBlank() -> "No matching people"
                                state.people.isEmpty() -> "No named people. Name some faces in Immich, then pull to refresh."
                                else -> "No other people"
                            }
                        )
                    }
                } else {
                    personItems(availablePeople, selected = false, imageLoader, onPersonClick)
                }
            }
        }
    }
}

private fun LazyListScope.personItems(
    people: List<ImmichPersonUiModel>,
    selected: Boolean,
    imageLoader: coil3.ImageLoader,
    onPersonClick: (String) -> Unit
) {
    itemsIndexed(
        items = people,
        key = { _, person -> person.id },
        contentType = { _, _ -> "person_item" }
    ) { index, person ->
        PersonPickerRow(
            person = person,
            imageLoader = imageLoader,
            selected = selected,
            onClick = { onPersonClick(person.id) },
            modifier = Modifier
                .animateItem()
                .groupItem(index, people.size)
        )
    }
}

@Composable
private fun PersonPickerRow(
    person: ImmichPersonUiModel,
    imageLoader: coil3.ImageLoader,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ListItem(
        modifier = modifier.toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() }),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { PersonAvatar(person, imageLoader, Modifier.size(56.dp)) },
        headlineContent = { Text(person.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingContent = { Checkbox(checked = selected, onCheckedChange = null) }
    )
}

@Composable
internal fun PersonAvatar(person: ImmichPersonUiModel, imageLoader: coil3.ImageLoader, modifier: Modifier = Modifier) {
    val avatarModifier = modifier.clip(CircleShape)
    if (person.thumbnailUrl != null) {
        AsyncImage(
            model = person.thumbnailUrl,
            imageLoader = imageLoader,
            contentDescription = person.name,
            contentScale = ContentScale.Crop,
            modifier = avatarModifier
        )
    } else {
        Box(
            modifier = avatarModifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.Person, contentDescription = person.name, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
