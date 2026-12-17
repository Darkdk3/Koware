package eu.kanade.tachiyomi.ui.manga.merge

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.kanade.presentation.manga.merge.MergeScreenState
import eu.kanade.presentation.manga.merge.MergeSearchScope
import eu.kanade.presentation.manga.merge.MergeSourceStatus
import eu.kanade.presentation.manga.merge.MergeCardItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.domain.merged.interactor.CreateMerge
import tachiyomi.domain.manga.model.Manga
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class MergeViewModel(
    initialManga: Manga,
    private val createMerge: CreateMerge = Injekt.get(),
) : ViewModel() {

    private val _state = MutableStateFlow(
        MergeScreenState(
            original = MergeCardItem(
                key = initialManga.id.toString(),
                title = initialManga.title,
                sourceName = initialManga.source.toString(),
            ),
            query = "",
            scope = MergeSearchScope.GlobalSearch,
            selectedSourceCount = 0,
            hasSearched = false,
            isSearching = false,
            sourceResults = emptyList(),
            selectedResults = emptyList(),
            primaryKey = initialManga.id.toString(),
        )
    )
    val state = _state.asStateFlow()

    fun search(query: String) {
        _state.update { it.copy(query = query, isSearching = true) }
        // Add search logic here
    }

    fun toggleResult(item: MergeCardItem) {
        _state.update { state ->
            val isSelected = state.selectedResults.any { it.key == item.key }
            val newSelected = if (isSelected) {
                state.selectedResults.filter { it.key != item.key }
            } else {
                state.selectedResults + item
            }
            state.copy(selectedResults = newSelected)
        }
    }
}
