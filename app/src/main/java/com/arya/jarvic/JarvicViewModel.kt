
package com.arya.jarvic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class JarvicViewModel : ViewModel() {

    private val _messages = MutableStateFlow(
        listOf(
            ChatMessage(
                "Hello! Main HURRY hoon. Batao, main tumhari kya help kar sakta hoon?",
                false
            )
        )
    )

    val messages = _messages.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy = _busy.asStateFlow()

    fun send(text: String) {
        val clean = text.trim()

        if (clean.isEmpty() || _busy.value) return

        _messages.value = _messages.value + ChatMessage(clean, true)
        _busy.value = true

        viewModelScope.launch {
            try {
                val answer = getOfflineResponse(clean)
                _messages.value = _messages.value + ChatMessage(answer, false)
            } catch (e: Exception) {
                _messages.value = _messages.value +
                    ChatMessage("Sorry, command process nahi ho paya.", false)
            } finally {
                _busy.value = false
            }
        }
    }

    private fun getOfflineResponse(message: String): String {
        val query = message.lowercase().trim()

        return when {
            query.contains("hello") ||
            query.contains("hi") ||
            query.contains("hey") ||
            query.contains("namaste") ||
            query.contains("नमस्ते") -> {
                "Hello! Main HURRY hoon. Aaj main aapki kya help kar sakta hoon?"
            }

            query.contains("your name") ||
            query.contains("tumhara naam") ||
            query.contains("naam kya") -> {
                "Mera naam HURRY hai. Main aapka personal assistant hoon."
            }

            query.contains("time") ||
            query.contains("samay") ||
            query.contains("kitne baje") -> {
                "Abhi ka time hai: " +
                    java.text.SimpleDateFormat(
                        "hh:mm a",
                        java.util.Locale.getDefault()
                    ).format(java.util.Date())
            }

            query.contains("date") ||
            query.contains("today") ||
            query.contains("aaj ki date") -> {
                "Aaj ki date hai: " +
                    java.text.SimpleDateFormat(
                        "dd MMMM yyyy",
                        java.util.Locale.getDefault()
                    ).format(java.util.Date())
            }

            query.contains("how are you") ||
            query.contains("kaise ho") -> {
                "Main bilkul ready hoon! Aap batao kaise ho?"
            }

            query.contains("thank") ||
            query.contains("shukriya") ||
            query.contains("धन्यवाद") -> {
                "You're welcome! Main hamesha help ke liye ready hoon."
            }

            query.contains("help") ||
            query.contains("kya kar sakte") -> {
                "Main abhi basic offline replies de sakta hoon. " +
                    "Aap time, date, greeting aur basic questions pooch sakte ho. " +
                    "Full AI conversation ke liye local AI model integrate karna baaki hai."
            }

            else -> {
                "Maine aapka message samjha, lekin abhi mere basic offline mode mein " +
                    "iska jawab available nahi hai. Full AI engine integration abhi baaki hai."
            }
        }
    }
}
