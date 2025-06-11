// HistoryRepository.kt
package com.kelompok4.eyewise.data

import androidx.lifecycle.asLiveData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class HistoryRepository(private val scanHistoryDao: ScanHistoryDao) {

    val allHistory = scanHistoryDao.getAllHistory().asLiveData()

    suspend fun insert(scanHistory: ScanHistory) {
        withContext(Dispatchers.IO) {
            scanHistoryDao.insert(scanHistory)
        }
    }

    suspend fun clearAll() {
        withContext(Dispatchers.IO) {
            scanHistoryDao.clearAll()
        }
    }
}