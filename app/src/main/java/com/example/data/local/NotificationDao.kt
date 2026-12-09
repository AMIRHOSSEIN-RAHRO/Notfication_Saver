package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.NotificationEntity
import kotlinx.coroutines.flow.Flow

data class AppCount(
    val packageName: String,
    val appName: String,
    val count: Int
)

data class AppDropdownInfo(
    val packageName: String,
    val appName: String
)

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY timestamp DESC LIMIT :limit")
    fun getAllNotifications(limit: Int): Flow<List<NotificationEntity>>

    @Query("""
        SELECT * FROM notifications 
        WHERE (title LIKE '%' || :query || '%' OR text LIKE '%' || :query || '%' OR appName LIKE '%' || :query || '%')
        ORDER BY timestamp DESC
        LIMIT :limit
    """)
    fun searchNotifications(query: String, limit: Int): Flow<List<NotificationEntity>>

    @Query("""
        SELECT * FROM notifications 
        WHERE isFavorite = 1 AND (title LIKE '%' || :query || '%' OR text LIKE '%' || :query || '%' OR appName LIKE '%' || :query || '%')
        ORDER BY timestamp DESC
        LIMIT :limit
    """)
    fun searchFavoriteNotifications(query: String, limit: Int): Flow<List<NotificationEntity>>

    @Query("""
        SELECT * FROM notifications 
        WHERE isFavorite = 1
        ORDER BY timestamp DESC
        LIMIT :limit
    """)
    fun getFavoriteNotifications(limit: Int): Flow<List<NotificationEntity>>

    @Query("""
        SELECT * FROM notifications 
        WHERE packageName = :packageName AND (title LIKE '%' || :query || '%' OR text LIKE '%' || :query || '%' OR appName LIKE '%' || :query || '%')
        ORDER BY timestamp DESC
        LIMIT :limit
    """)
    fun searchNotificationsByApp(packageName: String, query: String, limit: Int): Flow<List<NotificationEntity>>

    @Query("""
        SELECT * FROM notifications 
        WHERE packageName = :packageName
        ORDER BY timestamp DESC
        LIMIT :limit
    """)
    fun getNotificationsByApp(packageName: String, limit: Int): Flow<List<NotificationEntity>>

    @Query("SELECT DISTINCT packageName, appName FROM notifications ORDER BY appName ASC")
    fun getUniqueApps(): Flow<List<AppDropdownInfo>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationEntity): Long

    @Update
    suspend fun updateNotification(notification: NotificationEntity)

    @Query("DELETE FROM notifications WHERE id = :id")
    suspend fun deleteNotificationById(id: Long)

    @Query("DELETE FROM notifications")
    suspend fun deleteAllNotifications()

    @Query("DELETE FROM notifications WHERE timestamp < :beforeTimestamp")
    suspend fun deleteNotificationsOlderThan(beforeTimestamp: Long): Int

    @Query("SELECT COUNT(id) FROM notifications")
    fun getTotalCountFlow(): Flow<Int>

    @Query("SELECT COUNT(id) FROM notifications WHERE timestamp >= :startOfDay")
    fun getTodayCountFlow(startOfDay: Long): Flow<Int>

    @Query("SELECT packageName, appName, COUNT(id) as count FROM notifications GROUP BY packageName ORDER BY count DESC LIMIT :limit")
    fun getTopAppsFlow(limit: Int): Flow<List<AppCount>>
}
