package com.alaka_ala.flora.domain.viewmodels.bookmark

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.alaka_ala.flora.data.local.bookmark.BookmarkDao
import com.alaka_ala.flora.data.local.bookmark.BookmarkEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class BookmarksViewModel(
    dao: BookmarkDao
) : ViewModel() {

    val bookmarks: StateFlow<List<BookmarkEntity>> =
        dao.getBookmarks()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )
}

class BookmarksViewModelFactory(
    private val dao: BookmarkDao
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return BookmarksViewModel(dao) as T
    }
}