package com.example.studentaihelper.room

import androidx.lifecycle.LiveData
import com.example.studentaihelper.data.model.NoticeEntity

class NoticeLocalDataSource(private val noticeDao: NoticeDao) {

    fun getAllNoticesLiveData(): LiveData<List<NoticeEntity>> {
        return noticeDao.getAllNoticesLiveData()
    }

    suspend fun getAllNoticesList(): List<NoticeEntity> {
        return noticeDao.getAllNoticesList()
    }

    fun getNoticeByIdLiveData(id: String): LiveData<NoticeEntity?> {
        return noticeDao.getNoticeByIdLiveData(id)
    }

    suspend fun getNoticeById(id: String): NoticeEntity? {
        return noticeDao.getNoticeById(id)
    }

    suspend fun getUnnotifiedNotices(): List<NoticeEntity> {
        return noticeDao.getUnnotifiedNotices()
    }

    suspend fun exists(id: String): Boolean {
        return noticeDao.exists(id)
    }

    suspend fun insertNotice(notice: NoticeEntity) {
        noticeDao.insertNotice(notice)
    }

    suspend fun insertNotices(notices: List<NoticeEntity>): List<Long> {
        return noticeDao.insertAll(notices)
    }

    suspend fun updateNotice(notice: NoticeEntity) {
        noticeDao.updateNotice(notice)
    }

    suspend fun markAsNotified(id: String) {
        noticeDao.markAsNotified(id)
    }

    suspend fun deleteAll() {
        noticeDao.deleteAll()
    }
}
