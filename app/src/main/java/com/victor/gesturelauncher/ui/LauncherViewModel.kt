package com.victor.gesturelauncher.ui

import android.app.Application
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.victor.gesturelauncher.data.AppInfo
import com.victor.gesturelauncher.data.AppRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = AppRepository(app)
    private val launcherApps = app.getSystemService(LauncherApps::class.java)
    private val allApps = MutableStateFlow<List<AppInfo>>(emptyList())

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val apps: StateFlow<List<AppInfo>> =
        combine(allApps, _query) { list, q ->
            if (q.isBlank()) list else list.filter { it.label.contains(q.trim(), ignoreCase = true) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Android tells us when apps are installed/removed/updated, so we only reload then
    private val callback = object : LauncherApps.Callback() {
        override fun onPackageAdded(packageName: String, user: UserHandle) = refresh()
        override fun onPackageRemoved(packageName: String, user: UserHandle) = refresh()
        override fun onPackageChanged(packageName: String, user: UserHandle) = refresh()
        override fun onPackagesAvailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = refresh()
        override fun onPackagesUnavailable(packageNames: Array<String>, user: UserHandle, replacing: Boolean) = refresh()
    }

    init {
        refresh()
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
    }

    override fun onCleared() {
        launcherApps.unregisterCallback(callback)
    }

    private fun refresh() {
        viewModelScope.launch {
            allApps.value = withContext(Dispatchers.IO) { repo.loadApps() }
        }
    }

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
    }
}