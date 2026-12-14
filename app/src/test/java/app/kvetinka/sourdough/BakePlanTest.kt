package app.kvetinka.sourdough

import org.junit.Assert.assertEquals
import org.junit.Test

class BakePlanTest {
    private val h = 3_600_000L
    private val m = 60_000L

    @Test fun foldsLengthIsSetsTimesInterval() {
        val f = BakePlan.DEFAULT.first { it.key == "folds" }
        assertEquals(120, f.length)
        assertEquals(150, f.copy(sets = 5).length)
    }

    @Test fun totalExcludesPreheatAndCooling() {
        // 300+45+15+120+150+30+10+720+20+25
        assertEquals(1435, BakePlan.minutesUntilOut(BakePlan.DEFAULT))
    }

    @Test fun backwardsPlanEndsAtOutTime() {
        val out = 100 * h
        val t = BakePlan.startTimes(BakePlan.DEFAULT, out)
        val s = BakePlan.DEFAULT
        assertEquals(out - 1435 * m, t[0])
        val lidOff = s.indexOfFirst { it.key == "lidoff" }
        assertEquals(out, t[lidOff] + s[lidOff].length * m)
    }

    @Test fun preheatStartsBeforeLidOn() {
        val s = BakePlan.DEFAULT
        val t = BakePlan.forward(s, 0)
        val pre = s.indexOfFirst { it.key == "preheat" }
        val on = s.indexOfFirst { it.key == "lidon" }
        assertEquals(t[on] - 45 * m, t[pre])
    }

    @Test fun ratioAndHydration() {
        assertEquals("1:1:1", BakePlan.ratio(50, 50, 50))
        assertEquals("1:5:5", BakePlan.ratio(20, 100, 100))
        assertEquals("1:2:1.5", BakePlan.ratio(40, 80, 60))
        assertEquals(75, BakePlan.hydration(400, 300))
    }
}
