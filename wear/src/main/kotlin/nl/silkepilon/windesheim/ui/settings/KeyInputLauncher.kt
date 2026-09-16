package nl.silkepilon.windesheim.ui.settings

import android.app.RemoteInput
import android.content.Intent
import androidx.wear.input.RemoteInputIntentHelper

object KeyValidation {
    private val guid = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    fun extractKey(input: String): String? = guid.find(input)?.value?.lowercase()
}

object KeyInputLauncher {
    const val RESULT_KEY = "ical_key"
    fun intent(): Intent {
        val intent = RemoteInputIntentHelper.createActionRemoteInputIntent()
        val ri = RemoteInput.Builder(RESULT_KEY).setLabel("Sleutel (na key=)").setAllowFreeFormInput(true).build()
        RemoteInputIntentHelper.putRemoteInputsExtra(intent, listOf(ri))
        return intent
    }
    fun result(data: Intent?): String? = data?.let { RemoteInput.getResultsFromIntent(it)?.getCharSequence(RESULT_KEY)?.toString() }
}
