package com.dualwave.player

import android.app.Application
import com.dualwave.player.bluetooth.DualBluetoothManager
import com.dualwave.player.data.db.DualWaveDatabase
import com.dualwave.player.data.mediastore.MediaStoreScanner
import com.dualwave.player.data.repository.MusicRepository
import com.dualwave.player.playback.AudioPlayerController

class DualWaveApp : Application() {

    lateinit var database: DualWaveDatabase
        private set

    lateinit var repository: MusicRepository
        private set

    lateinit var bluetoothManager: DualBluetoothManager
        private set

    lateinit var playerController: AudioPlayerController
        private set

    override fun onCreate() {
        super.onCreate()
        database = DualWaveDatabase.getInstance(this)
        val scanner = MediaStoreScanner(contentResolver)
        repository = MusicRepository(scanner, database.dualWaveDao())
        bluetoothManager = DualBluetoothManager(this)
        playerController = AudioPlayerController(this, repository)
    }
}
