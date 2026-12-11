package com.mpora.app

import com.mpora.app.data.GpsQuality
import com.mpora.app.data.SpeedStatus
import com.mpora.app.data.StatusLogic
import org.junit.Assert.assertEquals
import org.junit.Test

class StatusLogicTest {
    @Test fun safeWellUnderLimit() = assertEquals(SpeedStatus.SAFE, StatusLogic.status(46.0, 50))

    @Test fun warningNearLimit() = assertEquals(SpeedStatus.WARNING, StatusLogic.status(48.0, 50))

    @Test fun warningSlightlyOver() = assertEquals(SpeedStatus.WARNING, StatusLogic.status(53.0, 50))

    @Test fun warningAtExactMargin() = assertEquals(SpeedStatus.WARNING, StatusLogic.status(60.0, 50))

    @Test fun violationBeyondMargin() = assertEquals(SpeedStatus.VIOLATION, StatusLogic.status(68.0, 50))

    @Test fun differenceIsRounded() = assertEquals(18, StatusLogic.diff(67.6, 50))

    @Test fun gpsQuality() {
        assertEquals(GpsQuality.NONE, StatusLogic.quality(null))
        assertEquals(GpsQuality.GOOD, StatusLogic.quality(6f))
        assertEquals(GpsQuality.FAIR, StatusLogic.quality(18f))
        assertEquals(GpsQuality.POOR, StatusLogic.quality(40f))
    }
}
