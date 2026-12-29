package com.example

import android.app.Application
import android.content.Context
import com.example.data.backup.BackupRestoreManager
import com.example.data.export.ExportImportManager
import com.example.data.local.HamedNoteDatabase
import com.example.data.preferences.SettingsDataStore
import com.example.data.repository.AccountingRepository
import com.example.data.repository.ProductivityRepository
import com.example.service.OfflineNotificationManager

class AppContainer(context: Context) {
    val database: HamedNoteDatabase by lazy { HamedNoteDatabase.getInstance(context) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(context) }
    val accountingRepo: AccountingRepository by lazy { AccountingRepository(database) }
    val productivityRepo: ProductivityRepository by lazy { ProductivityRepository(database) }
    val backupManager: BackupRestoreManager by lazy { BackupRestoreManager(context, database) }
    val exportManager: ExportImportManager by lazy { ExportImportManager(context, accountingRepo) }
}

class HamedNoteApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        OfflineNotificationManager.createChannels(this)
    }
}
