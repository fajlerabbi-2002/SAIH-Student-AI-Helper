package com.example.studentaihelper.room

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.studentaihelper.data.model.NoticeEntity

@Dao
interface NoticeDao {

    @Query("SELECT * FROM notices ORDER BY firstDetectedAt DESC")
    fun getAllNoticesLiveData(): LiveData<List<NoticeEntity>>

    @Query("SELECT * FROM notices ORDER BY firstDetectedAt DESC")
    suspend fun getAllNoticesList(): List<NoticeEntity>

    @Query("SELECT * FROM notices WHERE id = :id LIMIT 1")
    suspend fun getNoticeById(id: String): NoticeEntity?

    @Query("SELECT * FROM notices WHERE id = :id LIMIT 1")
    fun getNoticeByIdLiveData(id: String): LiveData<NoticeEntity?>

    @Query("SELECT * FROM notices WHERE isNotified = 0 ORDER BY firstDetectedAt DESC")
    suspend fun getUnnotifiedNotices(): List<NoticeEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNotice(notice: NoticeEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(notices: List<NoticeEntity>): List<Long>

    @Update
    suspend fun updateNotice(notice: NoticeEntity)

    @Query("UPDATE notices SET isNotified = 1 WHERE id = :id")
    suspend fun markAsNotified(id: String)

    @Query("SELECT EXISTS(SELECT 1 FROM notices WHERE id = :id)")
    suspend fun exists(id: String): Boolean

    @Query("SELECT COUNT(*) FROM notices")
    suspend fun getCount(): Int

    @Query("DELETE FROM notices")
    suspend fun deleteAll()
}
