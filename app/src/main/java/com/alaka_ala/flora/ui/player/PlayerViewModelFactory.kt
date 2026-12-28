package com.alaka_ala.flora.ui.player

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.alaka_ala.flora.domain.player.PlayerSourceId

class PlayerViewModelFactory(
    private val context: Context,
    private val sourceId: PlayerSourceId,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(PlayerViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return PlayerViewModel(context.applicationContext, sourceId) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
