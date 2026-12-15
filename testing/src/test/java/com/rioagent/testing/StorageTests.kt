package com.rioagent.testing

import com.rioagent.memory.AgriculturalDatabase
import com.rioagent.memory.FieldEntity
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.Assert.*
import kotlinx.coroutines.runBlocking

class StorageTests {

    @Test
    fun fieldEntityPersistsAndReadsBack() {
        runBlocking {
            val db = AgriculturalDatabase.getInstance(
                ApplicationProvider.getApplicationContext<android.content.Context>()
            )
            db.fieldDao().deleteAll()
            db.fieldDao().insert(
                fieldId = "f1", name = "North Field", boundsLeft = 0, boundsTop = 0,
                boundsRight = 100, boundsBottom = 100, cropType = "wheat",
                growthStage = 0.5f, isHarvestReady = false, isPlowed = true,
                isPlanted = true, lastObservedNs = 12345, confidence = 0.9f
            )
            val all = db.fieldDao().getAll()
            assertEquals(1, all.size)
            assertEquals("North Field", all[0].name)
            assertEquals("wheat", all[0].cropType)
            db.fieldDao().deleteAll()
        }
    }

    @Test
    fun harvestReadyQueryWorks() {
        runBlocking {
            val db = AgriculturalDatabase.getInstance(
                ApplicationProvider.getApplicationContext<android.content.Context>()
            )
            db.fieldDao().deleteAll()
            db.fieldDao().insert(
                fieldId = "h1", name = "Harvest Field", boundsLeft = 0, boundsTop = 0,
                boundsRight = 50, boundsBottom = 50, cropType = "corn",
                growthStage = 1.0f, isHarvestReady = true, isPlowed = true,
                isPlanted = true, lastObservedNs = 12345, confidence = 0.95f
            )
            val ready = db.fieldDao().getHarvestReady()
            assertEquals(1, ready.size)
            db.fieldDao().deleteAll()
        }
    }
}
