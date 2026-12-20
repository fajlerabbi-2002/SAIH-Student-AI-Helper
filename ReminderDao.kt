package com.example.studentaihelper.room

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.studentaihelper.data.model.ReminderEntity

@Dao
interface ReminderDao {

    @Query("SELECT * FROM reminders ORDER BY triggerAt ASC")
    fun getAllRemindersLiveData(): LiveData<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getReminderById(id: Long): ReminderEntity?

    @Insert
    suspend fun insert(reminder: ReminderEntity): Long

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Long)
}
