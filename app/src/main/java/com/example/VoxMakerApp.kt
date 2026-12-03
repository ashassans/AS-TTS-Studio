package com.example

import android.app.Application
import com.example.data.audio.AudioFileStore
import com.example.data.audio.SequentialAudioPlayer
import com.example.data.local.BackupManager
import com.example.data.local.KeystoreVault
import com.example.data.local.PreferencesStore
import com.example.data.local.db.VoxMakerDatabase
import com.example.data.network.ApiDebugLogStore
import com.example.data.network.GatewayApiClient
import com.example.data.repository.VoxMakerRepository

class VoxMakerApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(application: Application) {
    private val database = VoxMakerDatabase.getInstance(application)
    private val dao = database.dao()
    val preferencesStore = PreferencesStore(application)
    val keystoreVault = KeystoreVault(application)
    val debugLogStore = ApiDebugLogStore()
    val gatewayApiClient = GatewayApiClient(debugLogStore)
    val audioFileStore = AudioFileStore(application)
    val audioPlayer = SequentialAudioPlayer(audioFileStore)
    val backupManager = BackupManager(dao, preferencesStore)

    val repository = VoxMakerRepository(
        dao = dao,
        preferencesStore = preferencesStore,
        keystoreVault = keystoreVault,
        gatewayClient = gatewayApiClient,
        audioFileStore = audioFileStore,
        audioPlayer = audioPlayer,
        debugLogStore = debugLogStore,
        backupManager = backupManager
    )
}
