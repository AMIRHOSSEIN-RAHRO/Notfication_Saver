package com.example.data.repository

import com.example.data.local.AppCount
import com.example.data.local.AppDropdownInfo
import com.example.data.local.NotificationDao
import com.example.data.model.NotificationEntity
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class NotificationRepository(private val notificationDao: NotificationDao) {

    fun getAllNotifications(limit: Int): Flow<List<NotificationEntity>> =
        notificationDao.getAllNotifications(limit)

    fun searchNotifications(query: String, limit: Int): Flow<List<NotificationEntity>> =
        if (query.isBlank()) {
            notificationDao.getAllNotifications(limit)
        } else {
            notificationDao.searchNotifications(query.trim(), limit)
        }

    fun searchFavoriteNotifications(query: String, limit: Int): Flow<List<NotificationEntity>> =
        if (query.isBlank()) {
            notificationDao.getFavoriteNotifications(limit)
        } else {
            notificationDao.searchFavoriteNotifications(query.trim(), limit)
        }

    fun searchNotificationsByApp(packageName: String, query: String, limit: Int): Flow<List<NotificationEntity>> =
        if (query.isBlank()) {
            notificationDao.getNotificationsByApp(packageName, limit)
        } else {
            notificationDao.searchNotificationsByApp(packageName, query.trim(), limit)
        }

    fun getUniqueApps(): Flow<List<AppDropdownInfo>> =
        notificationDao.getUniqueApps()

    suspend fun insertNotification(notification: NotificationEntity): Long =
        notificationDao.insertNotification(notification)

    suspend fun updateNotification(notification: NotificationEntity) =
        notificationDao.updateNotification(notification)

    suspend fun deleteNotificationById(id: Long) =
        notificationDao.deleteNotificationById(id)

    suspend fun deleteAllNotifications() =
        notificationDao.deleteAllNotifications()

    suspend fun deleteNotificationsOlderThan(beforeTimestamp: Long): Int =
        notificationDao.deleteNotificationsOlderThan(beforeTimestamp)

    fun getTotalCountFlow(): Flow<Int> =
        notificationDao.getTotalCountFlow()

    fun getTodayCountFlow(): Flow<Int> {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return notificationDao.getTodayCountFlow(calendar.timeInMillis)
    }

    fun getTopAppsFlow(limit: Int = 5): Flow<List<AppCount>> =
        notificationDao.getTopAppsFlow(limit)
}
