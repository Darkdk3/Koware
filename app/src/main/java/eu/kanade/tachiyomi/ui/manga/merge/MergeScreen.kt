package eu.kanade.tachiyomi.ui.manga.merge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.manga.merge.MergeScreenContent
import tachiyomi.domain.manga.model.Manga
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

class MergeScreen(
    private val manga: Manga,
) : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel: MergeViewModel = viewModel(factory = viewModelFactory {
            initializer {
                MergeViewModel(manga)
            }
        })
        val state by viewModel.state.collectAsState()

        MergeScreenContent(
            state = state,
            onBackClick = { navigator.pop() },
            onOpenSourceSelection = { /* TODO */ },
            onScopeChange = { /* TODO */ },
            onQueryChange = viewModel::search,
            onSearch = { /* TODO */ },
            onToggleResult = viewModel::toggleResult,
            onPrimarySelected = { /* TODO */ },
            onConfirmMerge = { /* TODO */ },
        )
    }
}
