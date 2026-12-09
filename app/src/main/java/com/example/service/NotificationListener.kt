package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.data.local.NotificationDatabase
import com.example.data.local.SettingsManager
import com.example.data.model.NotificationEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationListener : NotificationListenerService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO)
    private lateinit var database: NotificationDatabase
    private lateinit var settingsManager: SettingsManager

    companion object {
        private const val TAG = "NotificationListener"

        fun requestRebindService(context: Context) {
            Log.d(TAG, "Requesting rebind for NotificationListener")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try {
                    requestRebind(ComponentName(context, NotificationListener::class.java))
                    Log.d(TAG, "Successfully called requestRebind")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to call requestRebind, falling back to toggle", e)
                    toggleServiceComponent(context)
                }
            } else {
                toggleServiceComponent(context)
            }
        }

        fun toggleServiceComponent(context: Context) {
            Log.d(TAG, "Toggling service component to force system re-bind")
            val pm = context.packageManager
            val componentName = ComponentName(context, NotificationListener::class.java)
            try {
                pm.setComponentEnabledSetting(
                    componentName,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
                pm.setComponentEnabledSetting(
                    componentName,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
                Log.d(TAG, "Successfully toggled service component")
            } catch (e: Exception) {
                Log.e(TAG, "Error toggling service component", e)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        database = NotificationDatabase.getDatabase(applicationContext)
        settingsManager = SettingsManager(applicationContext)
        Log.d(TAG, "Notification Listener Service Created")
        
        // Auto-clean old records on service startup
        cleanOldNotifications()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d(TAG, "Notification Listener connected successfully and listening.")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.d(TAG, "Notification Listener disconnected from system.")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return

        val packageName = sbn.packageName
        if (packageName == applicationContext.packageName) {
            Log.d("NotificationListener", "Skipping app's own notification to avoid duplication")
            return
        }

        if (settingsManager.isPackageBlacklisted(packageName)) {
            Log.d("NotificationListener", "Skipping blacklisted package: $packageName")
            return
        }

        val notification = sbn.notification ?: return
        val extras = notification.extras ?: android.os.Bundle()

        var title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        var text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        
        // If both are empty, provide a fallback description instead of skipping
        if (title.isBlank() && text.isBlank()) {
            title = "[System Event/Status]"
            text = "An empty or silent notification was posted."
        }

        serviceScope.launch {
            try {
                val pm = packageManager
                val appLabel = try {
                    val appInfo = pm.getApplicationInfo(packageName, 0)
                    pm.getApplicationLabel(appInfo).toString()
                } catch (e: PackageManager.NameNotFoundException) {
                    packageName
                }

                val entity = NotificationEntity(
                    packageName = packageName,
                    appName = appLabel,
                    title = title,
                    text = text,
                    timestamp = sbn.postTime
                )

                database.notificationDao().insertNotification(entity)
                Log.d("NotificationListener", "Saved notification from: $appLabel")
            } catch (e: Exception) {
                Log.e("NotificationListener", "Error saving notification", e)
            }
        }
    }

    private fun cleanOldNotifications() {
        serviceScope.launch {
            try {
                val cutoff = settingsManager.getCutoffTimestamp()
                if (cutoff != null) {
                    val deletedCount = database.notificationDao().deleteNotificationsOlderThan(cutoff)
                    Log.d("NotificationListener", "Auto-cleaned $deletedCount old notifications based on cutoff: $cutoff")
                }
            } catch (e: Exception) {
                Log.e("NotificationListener", "Error auto-cleaning old notifications", e)
            }
        }
    }
}
