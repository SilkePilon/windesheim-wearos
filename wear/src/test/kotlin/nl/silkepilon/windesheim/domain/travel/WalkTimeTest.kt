package nl.silkepilon.windesheim.domain.travel

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WalkTimeTest {
    @Test fun `campus to Zwolle station is about 700 m and 12 min by formula`() {
        val m = WalkTime.haversineMeters(52.4995, 6.0840, 52.5048, 6.0916)   // Windesheim campus -> Zwolle station
        assertThat(m).isWithin(120.0).of(780.0)
        assertThat(WalkTime.minutes(700.0)).isEqualTo(12)   // ceil(700*1.3/80)
    }
    @Test fun `zero distance is zero minutes`() { assertThat(WalkTime.minutes(0.0)).isEqualTo(0) }
}
