package com.streamflow.iptv.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.streamflow.iptv.domain.repository.UserLibraryRepository
import com.streamflow.iptv.player.StreamFlowPlayerSession

class PlayerViewModelFactory(
    private val repository: UserLibraryRepository,
    private val sessionFactory: () -> StreamFlowPlayerSession,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(PlayerViewModel::class.java)) {
            throw IllegalArgumentException("Unknown ViewModel class")
        }
        @Suppress("UNCHECKED_CAST")
        return PlayerViewModel(repository, sessionFactory) as T
    }
}
