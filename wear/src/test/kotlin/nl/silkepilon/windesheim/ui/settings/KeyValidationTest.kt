package nl.silkepilon.windesheim.ui.settings

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class KeyValidationTest {
    @Test fun `accepts bare guid`() { assertThat(KeyValidation.extractKey(" 6015C61D-105f-48ca-aabc-d160903aa30e ")).isEqualTo("6015c61d-105f-48ca-aabc-d160903aa30e") }
    @Test fun `accepts full url`() { assertThat(KeyValidation.extractKey("https://ical.windesheim.nl/api/Rooster-v10?culture=en&key=6015c61d-105f-48ca-aabc-d160903aa30e")).isEqualTo("6015c61d-105f-48ca-aabc-d160903aa30e") }
    @Test fun `rejects garbage`() { assertThat(KeyValidation.extractKey("hello")).isNull() }
}
