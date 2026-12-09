package com.victor.gesturelauncher.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.victor.gesturelauncher.data.AppInfo
import com.victor.gesturelauncher.data.AppRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = AppRepository(app)
    private val allApps = MutableStateFlow<List<AppInfo>>(emptyList())

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /** The apps to show, filtered by the search bar. */
    val apps: StateFlow<List<AppInfo>> =
        combine(allApps, _query) { list, q ->
            if (q.isBlank()) list else list.filter { it.label.contains(q.trim(), ignoreCase = true) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Reloads the app list. Called every time the home screen comes back,
     * so newly installed / uninstalled apps show up.
     * (Later upgrade: listen for package changes with LauncherApps.Callback + cache icons.)
     */
    fun refresh() {
        viewModelScope.launch {
            allApps.value = withContext(Dispatchers.IO) { repo.loadApps() }
        }
    }

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
    }
}
