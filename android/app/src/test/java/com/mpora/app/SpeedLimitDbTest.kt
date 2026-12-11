package com.mpora.app

import com.mpora.app.data.SpeedLimitDb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeedLimitDbTest {
    // Town at (0,0) radius 1 km. Tagged road, untagged town road, untagged rural road, a school zone.
    private val json = """
    {"meta":{"region":"T","rules":{"builtUpKmh":50,"openRoadKmh":80,"zoneKmh":30,"fallbackKmh":50},
      "builtUp":[{"name":"Town","lat":0.0,"lon":0.0,"radiusM":1000}]},
     "zones":[[0.0000,0.0100,100,"school","Test School"]],
     "roads":[
       {"n":"Tagged Rd","c":"primary","m":60,"p":[0.0,-0.0050,0.0,-0.0040]},
       {"n":"Town Rd","c":"secondary","m":null,"p":[0.0,0.0000,0.0,0.0010]},
       {"n":"Rural Hwy","c":"primary","m":null,"p":[0.0,0.0500,0.0,0.0510]},
       {"n":"Lane","c":"residential","m":null,"p":[0.0,0.0600,0.0,0.0610]},
       {"n":"School Rd","c":"tertiary","m":null,"p":[0.0,0.0095,0.0,0.0105]}
     ]}"""
    private val db = SpeedLimitDb.parse(json)

    @Test fun postedSpeedWins() {
        val r = db.lookup(0.0, -0.0045)
        assertEquals(60, r.limitKmh); assertEquals(2, r.layer); assertEquals("Tagged Rd", r.roadName)
    }

    @Test fun townRoadIsFifty() = assertEquals(50, db.lookup(0.0, 0.0005).limitKmh)

    @Test fun ruralPrimaryIsEighty() = assertEquals(80, db.lookup(0.0, 0.0505).limitKmh)

    @Test fun ruralResidentialIsFifty() = assertEquals(50, db.lookup(0.0, 0.0605).limitKmh)

    @Test fun schoolZoneOverridesRoadAndKeepsRoadName() {
        val r = db.lookup(0.0, 0.0100)
        assertEquals(30, r.limitKmh); assertEquals(1, r.layer); assertEquals("School Rd", r.roadName)
    }

    @Test fun faraway_usesFallback() {
        val r = db.lookup(0.5, 0.5)
        assertEquals(50, r.limitKmh); assertEquals(3, r.layer); assertNull(r.roadName)
    }

    @Test fun roadTooFarIsIgnored() = assertEquals(3, db.lookup(0.001, 0.0505).layer)
}
