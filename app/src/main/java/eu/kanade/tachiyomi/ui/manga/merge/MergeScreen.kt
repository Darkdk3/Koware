package eu.kanade.tachiyomi.ui.manga.merge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.manga.merge.MergeScreenContent
import eu.kanade.tachiyomi.ui.manga.MangaScreen
import tachiyomi.domain.manga.model.Manga
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import mihon.feature.migration.config.MigrationConfigScreen

class MergeScreen(
    private val manga: Manga,
    private val initialDuplicate: Manga? = null,
) : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel: MergeViewModel = viewModel(factory = viewModelFactory {
            initializer {
                MergeViewModel(manga, initialDuplicate)
            }
        })
        val state by viewModel.state.collectAsState()

        LaunchedEffect(Unit) {
            viewModel.mergeCompletedEvent.collect { mergedMangaId ->
                navigator.replace(MangaScreen(mergedMangaId))
            }
        }

        MergeScreenContent(
            state = state,
            onBackClick = { navigator.pop() },
            onOpenSourceSelection = {
                navigator.push(MigrationConfigScreen(manga.id))
            },
            onScopeChange = viewModel::setScope,
            onQueryChange = viewModel::updateQuery,
            onSearch = viewModel::search,
            onToggleResult = viewModel::toggleResult,
            onPrimarySelected = viewModel::setPrimary,
            onConfirmMerge = viewModel::confirmMerge,
        )
    }
}
