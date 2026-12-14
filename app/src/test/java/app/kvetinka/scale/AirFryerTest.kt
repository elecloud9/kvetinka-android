package app.kvetinka.scale

import org.junit.Assert.assertEquals
import org.junit.Test

class AirFryerTest {
    @Test fun ovenStep() = assertEquals(
        "Preheat the air fryer to 180°C and bake for 20 minutes.",
        AirFryer.step("Preheat the oven to 200°C and bake for 25 minutes."),
    )
    @Test fun fahrenheitAndRange() = assertEquals(
        "Roast at 400°F for 24–32 minutes.",
        AirFryer.step("Roast at 425°F for 30-40 minutes."),
    )
    @Test fun nonHeatMinutesUntouched() = assertEquals(
        "Let the dough rest for 30 minutes.",
        AirFryer.step("Let the dough rest for 30 minutes."),
    )
    @Test fun timer() = assertEquals(960, AirFryer.timerSeconds(1200))
}
