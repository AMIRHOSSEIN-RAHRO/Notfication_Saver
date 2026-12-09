package com.example.data.local

import android.content.Context
import android.content.SharedPreferences

class SettingsManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("notification_saver_prefs", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_DELETE_INTERVAL = "delete_interval"
        private const val DEFAULT_INTERVAL = "forever"
        private const val KEY_BLACKLIST = "blacklist_packages"
    }

    fun getDeleteInterval(): String {
        return prefs.getString(KEY_DELETE_INTERVAL, DEFAULT_INTERVAL) ?: DEFAULT_INTERVAL
    }

    fun setDeleteInterval(interval: String) {
        prefs.edit().putString(KEY_DELETE_INTERVAL, interval).apply()
    }

    fun getBlacklistedPackages(): Set<String> {
        return prefs.getStringSet(KEY_BLACKLIST, emptySet()) ?: emptySet()
    }

    fun isPackageBlacklisted(packageName: String): Boolean {
        return getBlacklistedPackages().contains(packageName)
    }

    fun addToBlacklist(packageName: String) {
        val current = getBlacklistedPackages().toMutableSet()
        current.add(packageName)
        prefs.edit().putStringSet(KEY_BLACKLIST, current).apply()
    }

    fun removeFromBlacklist(packageName: String) {
        val current = getBlacklistedPackages().toMutableSet()
        current.remove(packageName)
        prefs.edit().putStringSet(KEY_BLACKLIST, current).apply()
    }

    /**
     * Calculates the cut-off timestamp based on current setting.
     * Anything before this timestamp should be deleted.
     * Returns null if set to "forever".
     */
    fun getCutoffTimestamp(): Long? {
        val interval = getDeleteInterval()
        if (interval == "forever") return null

        val now = System.currentTimeMillis()
        val days = when (interval) {
            "7_days" -> 7L
            "30_days" -> 30L
            "90_days" -> 90L
            "180_days" -> 180L
            else -> return null
        }
        return now - (days * 24 * 60 * 60 * 1000L)
    }
}
