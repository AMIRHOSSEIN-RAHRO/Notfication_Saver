package com.example.ui.viewmodel

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppCount
import com.example.data.local.AppDropdownInfo
import com.example.data.local.NotificationDatabase
import com.example.data.local.SettingsManager
import com.example.data.model.NotificationEntity
import com.example.data.repository.NotificationRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationViewModel(application: Application) : AndroidViewModel(application) {

    companion object {
        const val PAGE_SIZE = 30
    }

    private val repository: NotificationRepository
    private val settingsManager: SettingsManager

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedAppFilter = MutableStateFlow("all")
    val selectedAppFilter = _selectedAppFilter.asStateFlow()

    private val _isFavoritesOnly = MutableStateFlow(false)
    val isFavoritesOnly = _isFavoritesOnly.asStateFlow()

    private val _deleteInterval = MutableStateFlow("forever")
    val deleteInterval = _deleteInterval.asStateFlow()

    private val _isNotificationAccessGranted = MutableStateFlow(false)
    val isNotificationAccessGranted = _isNotificationAccessGranted.asStateFlow()

    private val _blacklistedPackages = MutableStateFlow<Set<String>>(emptySet())
    val blacklistedPackages = _blacklistedPackages.asStateFlow()

    private val _displayLimit = MutableStateFlow(PAGE_SIZE)
    val displayLimit = _displayLimit.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore = _isLoadingMore.asStateFlow()

    private data class NotificationFilterParams(
        val query: String,
        val appFilter: String,
        val favsOnly: Boolean,
        val limit: Int
    )

    init {
        val database = NotificationDatabase.getDatabase(application)
        repository = NotificationRepository(database.notificationDao())
        settingsManager = SettingsManager(application)
        _deleteInterval.value = settingsManager.getDeleteInterval()
        _blacklistedPackages.value = settingsManager.getBlacklistedPackages()
        checkPermission()
        performAutoClean()
    }

    fun addToBlacklist(packageName: String) {
        settingsManager.addToBlacklist(packageName)
        _blacklistedPackages.value = settingsManager.getBlacklistedPackages()
    }

    fun removeFromBlacklist(packageName: String) {
        settingsManager.removeFromBlacklist(packageName)
        _blacklistedPackages.value = settingsManager.getBlacklistedPackages()
    }

    // Reactive notification list based on search, filters, favorites, and 30-item pagination
    val notifications: StateFlow<List<NotificationEntity>> = combine(
        _searchQuery,
        _selectedAppFilter,
        _isFavoritesOnly,
        _displayLimit
    ) { query, appFilter, favsOnly, limit ->
        NotificationFilterParams(query, appFilter, favsOnly, limit)
    }.flatMapLatest { params ->
        if (params.favsOnly) {
            repository.searchFavoriteNotifications(params.query, params.limit)
        } else if (params.appFilter != "all") {
            repository.searchNotificationsByApp(params.appFilter, params.query, params.limit)
        } else {
            repository.searchNotifications(params.query, params.limit)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val hasMore: StateFlow<Boolean> = combine(notifications, _displayLimit) { list, limit ->
        list.size >= limit
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val uniqueApps: StateFlow<List<AppDropdownInfo>> = repository.getUniqueApps()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val statsTotal: StateFlow<Int> = repository.getTotalCountFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    val statsToday: StateFlow<Int> = repository.getTodayCountFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    val topApps: StateFlow<List<AppCount>> = repository.getTopAppsFlow(5)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        _displayLimit.value = PAGE_SIZE
    }

    fun setAppFilter(packageName: String) {
        _selectedAppFilter.value = packageName
        _displayLimit.value = PAGE_SIZE
    }

    fun toggleFavoritesOnly() {
        _isFavoritesOnly.value = !_isFavoritesOnly.value
        _displayLimit.value = PAGE_SIZE
    }

    fun loadMore() {
        if (_isLoadingMore.value) return
        val currentSize = notifications.value.size
        if (currentSize >= _displayLimit.value) {
            _isLoadingMore.value = true
            _displayLimit.value += PAGE_SIZE
            viewModelScope.launch {
                delay(250)
                _isLoadingMore.value = false
            }
        }
    }

    fun setDeleteInterval(interval: String) {
        viewModelScope.launch {
            _deleteInterval.value = interval
            settingsManager.setDeleteInterval(interval)
            performAutoClean()
        }
    }

    fun toggleFavorite(notification: NotificationEntity) {
        viewModelScope.launch {
            repository.updateNotification(notification.copy(isFavorite = !notification.isFavorite))
        }
    }

    fun deleteNotification(notification: NotificationEntity) {
        viewModelScope.launch {
            repository.deleteNotificationById(notification.id)
        }
    }

    fun clearAllNotifications() {
        viewModelScope.launch {
            repository.deleteAllNotifications()
            _displayLimit.value = PAGE_SIZE
        }
    }

    fun checkPermission() {
        val context = getApplication<Application>()
        val pkgName = context.packageName
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        var isEnabled = false
        if (!flat.isNullOrEmpty()) {
            val names = flat.split(":")
            for (name in names) {
                val cn = ComponentName.unflattenFromString(name)
                if (cn != null && cn.packageName == pkgName) {
                    isEnabled = true
                    break
                }
            }
        }
        _isNotificationAccessGranted.value = isEnabled
        if (isEnabled) {
            com.example.service.NotificationListener.requestRebindService(context)
        }
    }

    fun performAutoClean() {
        viewModelScope.launch {
            val cutoff = settingsManager.getCutoffTimestamp()
            if (cutoff != null) {
                repository.deleteNotificationsOlderThan(cutoff)
            }
        }
    }

    fun sendTestNotification() {
        val context = getApplication<Application>()
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "test_notifications_channel"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                context.getString(R.string.test_notif_title),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.test_panel_desc)
                enableLights(true)
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(context.getString(R.string.test_notif_title))
            .setContentText(context.getString(R.string.test_notif_content))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            notificationManager.notify(System.currentTimeMillis().toInt(), notification)
        } catch (e: Exception) {
            Log.e("NotificationViewModel", "Error notifying test notification", e)
        }

        // Directly store the test notification so it is guaranteed to appear in the app list immediately
        viewModelScope.launch {
            try {
                val entity = NotificationEntity(
                    packageName = context.packageName,
                    appName = context.getString(R.string.app_name),
                    title = context.getString(R.string.test_notif_title),
                    text = context.getString(R.string.test_notif_content),
                    timestamp = System.currentTimeMillis()
                )
                repository.insertNotification(entity)
            } catch (e: Exception) {
                Log.e("NotificationViewModel", "Error saving test notification into DB", e)
            }
        }

        Toast.makeText(
            context,
            context.getString(R.string.test_notif_sent),
            Toast.LENGTH_SHORT
        ).show()
    }
}
