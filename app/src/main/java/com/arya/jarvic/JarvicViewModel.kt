package com.arya.jarvic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class JarvicViewModel : ViewModel() {
    private val api = JarvicApi()
    private val _messages = MutableStateFlow(listOf(ChatMessage("Hello! Main JARVIC hoon. Batao, main tumhari kya help kar sakta hoon?", false)))
    val messages = _messages.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    fun send(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || _busy.value) return
        val previous = _messages.value
        _messages.value = previous + ChatMessage(clean, true)
        _busy.value = true
        viewModelScope.launch {
            try {
                val answer = api.ask(clean, previous)
                _messages.value = _messages.value + ChatMessage(answer, false)
            } catch (e: Exception) {
                _messages.value = _messages.value + ChatMessage("Connection issue: ${e.message ?: "Unknown error"}", false)
            } finally { _busy.value = false }
        }
    }
}
