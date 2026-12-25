package eu.kanade.tachiyomi.ui.manga.merge

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.manga.merge.MergeCardItem
import eu.kanade.presentation.manga.merge.MergeScreenState
import eu.kanade.presentation.manga.merge.MergeSearchScope
import eu.kanade.presentation.manga.merge.MergeSourceResult
import eu.kanade.presentation.manga.merge.MergeSourceStatus
import eu.kanade.tachiyomi.source.isNovelSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import mihon.domain.manga.model.toDomainManga
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.manga.interactor.NetworkToLocalManga
import tachiyomi.domain.manga.model.Manga
import tachiyomi.domain.merged.interactor.CreateMerge
import tachiyomi.domain.source.service.SourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class MergeViewModel(
    private val initialManga: Manga,
    private val initialDuplicate: Manga? = null,
    private val createMerge: CreateMerge = Injekt.get(),
    private val sourceManager: SourceManager = Injekt.get(),
    private val sourcePreferences: SourcePreferences = Injekt.get(),
    private val networkToLocalManga: NetworkToLocalManga = Injekt.get(),
) : ViewModel() {

    private val mangaMap = mutableMapOf<String, Manga>()
    private val _mergeCompletedEvent = Channel<Long>()
    val mergeCompletedEvent = _mergeCompletedEvent.receiveAsFlow()

    private var searchJob: Job? = null

    init {
        mangaMap["${initialManga.id}"] = initialManga
        if (initialDuplicate != null) {
            mangaMap["${initialDuplicate.id}"] = initialDuplicate
        }
    }

    private val initialOriginalCard = initialManga.toCardItem()
    private val initialSelectedCards = if (initialDuplicate != null) {
        listOf(initialDuplicate.toCardItem())
    } else {
        emptyList()
    }

    private val migrationSources = sourcePreferences.migrationSources.get()

    private val _state = MutableStateFlow(
        MergeScreenState(
            original = initialOriginalCard,
            query = "",
            scope = MergeSearchScope.SelectedSources,
            selectedSourceCount = migrationSources.size,
            hasSearched = false,
            isSearching = false,
            sourceResults = emptyList(),
            selectedResults = initialSelectedCards,
            primaryKey = initialOriginalCard.key,
        )
    )
    val state = _state.asStateFlow()

    fun updateQuery(query: String) {
        _state.update { it.copy(query = query) }
    }

    fun setScope(scope: MergeSearchScope) {
        _state.update { it.copy(scope = scope) }
        if (_state.value.query.isNotBlank()) {
            search()
        }
    }

    fun setPrimary(key: String) {
        _state.update { it.copy(primaryKey = key) }
    }

    fun toggleResult(item: MergeCardItem) {
        _state.update { state ->
            val isSelected = state.selectedResults.any { it.key == item.key }
            val newSelected = if (isSelected) {
                state.selectedResults.filter { it.key != item.key }
            } else {
                state.selectedResults + item
            }
            val newPrimary = if (isSelected && state.primaryKey == item.key) {
                state.original.key
            } else {
                state.primaryKey
            }
            state.copy(selectedResults = newSelected, primaryKey = newPrimary)
        }
    }

    fun search() {
        val query = _state.value.query
        if (query.isBlank()) return

        searchJob?.cancel()

        val enabledLanguages = sourcePreferences.enabledLanguages.get()
        val disabledSources = sourcePreferences.disabledSources.get()
        val migrationSourcesIds = sourcePreferences.migrationSources.get()

        val enabledSources = sourceManager.getAll()
            .filter { it.lang in enabledLanguages && "${it.id}" !in disabledSources }
            .filter { if (initialManga.isNovel) it.isNovelSource() else !it.isNovelSource() }

        val targetSources = if (_state.value.scope == MergeSearchScope.SelectedSources) {
            if (migrationSourcesIds.isNotEmpty()) {
                enabledSources.filter { it.id in migrationSourcesIds }
            } else {
                enabledSources
            }
        } else {
            enabledSources
        }

        _state.update {
            it.copy(
                hasSearched = true,
                isSearching = true,
                globalError = null,
                sourceResults = targetSources.map { source ->
                    MergeSourceResult(
                        sourceId = source.id,
                        sourceName = source.name,
                        status = MergeSourceStatus.Loading,
                    )
                }
            )
        }

        searchJob = viewModelScope.launchIO {
            targetSources.map { source ->
                async {
                    try {
                        val page = source.getSearchManga(1, query, source.getFilterList())
                        val mangas = page.mangas
                            .map { it.toDomainManga(source.id, source.isNovelSource()) }
                            .distinctBy { it.url }
                            .let { networkToLocalManga(it) }

                        val cardItems = mangas.map { manga ->
                            mangaMap["${manga.id}"] = manga
                            manga.toCardItem(source.name)
                        }

                        if (isActive) {
                            _state.update { currentState ->
                                val updatedResults = currentState.sourceResults.map { result ->
                                    if (result.sourceId == source.id) {
                                        result.copy(status = MergeSourceStatus.Success(cardItems))
                                    } else {
                                        result
                                    }
                                }
                                currentState.copy(sourceResults = updatedResults)
                            }
                        }
                    } catch (e: Exception) {
                        if (isActive) {
                            _state.update { currentState ->
                                val updatedResults = currentState.sourceResults.map { result ->
                                    if (result.sourceId == source.id) {
                                        result.copy(status = MergeSourceStatus.Error(e.message ?: "Unknown error"))
                                    } else {
                                        result
                                    }
                                }
                                currentState.copy(sourceResults = updatedResults)
                            }
                        }
                    }
                }
            }.awaitAll()

            _state.update { it.copy(isSearching = false) }
        }
    }

    fun confirmMerge() {
        val currentState = _state.value
        if (!currentState.canConfirm) return

        viewModelScope.launchIO {
            _state.update { it.copy(isConfirming = true) }

            val primaryKey = currentState.primaryKey
            val allCards = listOf(currentState.original) + currentState.selectedResults
            
            val sortedCards = allCards.sortedByDescending { it.key == primaryKey }
            val mangaList = sortedCards.mapNotNull { card -> mangaMap[card.key] }

            if (mangaList.size < 2) {
                _state.update { it.copy(isConfirming = false, globalError = "Select at least two manga to merge.") }
                return@launchIO
            }

            when (val result = createMerge.await(mangaList)) {
                is CreateMerge.Result.Success -> {
                    _mergeCompletedEvent.send(result.mergedMangaId)
                }
                is CreateMerge.Result.InternalError -> {
                    _state.update { it.copy(isConfirming = false, globalError = result.error.message ?: "Merge failed") }
                }
            }
        }
    }

    private fun Manga.toCardItem(sourceName: String = sourceManager.getOrStub(source).name): MergeCardItem {
        return MergeCardItem(
            key = "$id",
            title = title,
            sourceName = sourceName,
            coverModel = this,
            author = author,
            artist = artist,
            totalChapters = null,
            readChapters = null,
        )
    }
}
