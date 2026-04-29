package dev.tainakanchu.vic.data

import android.content.Context
import androidx.room.Room
import dev.tainakanchu.vic.data.db.AppDatabase
import dev.tainakanchu.vic.data.export.ResultExporter
import dev.tainakanchu.vic.data.storage.DocumentTreeScanner
import dev.tainakanchu.vic.data.storage.ThumbnailLoader
import dev.tainakanchu.vic.domain.SettingsRepository
import dev.tainakanchu.vic.domain.Verifier

interface AppContainer {
    val database: AppDatabase
    val verifier: Verifier
    val scanner: DocumentTreeScanner
    val sessionRepository: SessionRepository
    val settingsRepository: SettingsRepository
    val resultExporter: ResultExporter
    val thumbnailLoader: ThumbnailLoader
}

class DefaultAppContainer(private val context: Context) : AppContainer {
    override val database: AppDatabase by lazy {
        Room.databaseBuilder(context, AppDatabase::class.java, "vic.db")
            .fallbackToDestructiveMigration()
            .build()
    }

    override val verifier: Verifier by lazy { Verifier(context) }
    override val scanner: DocumentTreeScanner by lazy { DocumentTreeScanner(context) }
    override val sessionRepository: SessionRepository by lazy {
        SessionRepository(database.sessionDao(), database.fileResultDao())
    }
    override val settingsRepository: SettingsRepository by lazy { SettingsRepository(context) }
    override val resultExporter: ResultExporter by lazy { ResultExporter(context) }
    override val thumbnailLoader: ThumbnailLoader by lazy { ThumbnailLoader(context) }
}
