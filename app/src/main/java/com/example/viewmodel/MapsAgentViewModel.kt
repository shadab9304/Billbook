package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.agent.MapsAgentReply
import com.example.data.agent.MapsAgentRepository
import com.example.data.agent.PlaceholderMapsAgentRepository
import com.example.data.model.CustomerSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MapsChatMessage(
    val id: Long,
    val isUser: Boolean,
    val userText: String = "",
    val agentReply: MapsAgentReply? = null
)

class MapsAgentViewModel(
    private val repository: MapsAgentRepository = PlaceholderMapsAgentRepository()
) : ViewModel() {

    private val _messages = MutableStateFlow<List<MapsChatMessage>>(emptyList())
    val messages: StateFlow<List<MapsChatMessage>> = _messages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    fun sendQuery(
        query: String,
        customers: List<CustomerSummary>,
        businessAddress: String
    ) {
        val clean = query.trim()
        if (clean.isEmpty() || _isLoading.value) return

        val now = System.currentTimeMillis()
        _messages.value = _messages.value + MapsChatMessage(
            id = now,
            isUser = true,
            userText = clean
        )
        _isLoading.value = true

        viewModelScope.launch {
            val reply = repository.queryMapsAgent(
                userPrompt = clean,
                customers = customers,
                businessAddress = businessAddress
            )
            _messages.value = _messages.value + MapsChatMessage(
                id = System.currentTimeMillis() + 1L,
                isUser = false,
                agentReply = reply
            )
            _isLoading.value = false
        }
    }

    fun clearChat() {
        _messages.value = emptyList()
    }
}
