package com.alaka_ala.flora.ui.viewmodel.player

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressRepository
import com.alaka_ala.flora.domain.player.PlayerSourceId

class PlayerViewModelFactory(
    private val context: Context,
    private val sourceId: PlayerSourceId,
    private val progressRepository: PlaybackProgressRepository,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PlayerViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return PlayerViewModel(context.applicationContext, sourceId, progressRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
