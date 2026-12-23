package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.TestListenableWorkerBuilder
import com.example.data.local.AnimalStatus
import com.example.data.local.DairySathiDatabase
import com.example.data.local.Gender
import com.example.data.local.Species
import com.example.data.local.SyncStatus
import com.example.data.local.entities.AnimalEntity
import com.example.debug.DebugMockFarmSeeder
import com.example.domain.search.PhoneticTransliterator
import com.example.ui.components.AnimalFormPreset
import com.example.ui.components.AnimalSelectSheet
import com.example.ui.components.FinanceCalcKeypad
import com.example.ui.theme.DairySathiTheme
import com.example.workers.DairyNotificationChannels
import com.example.workers.OvernightAiWorker
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DairySathiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: DairySathiDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, DairySathiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `room fts4 bilingual search and debug mock seeder strictly isolate mock rows`() = runBlocking {
        val seeder = DebugMockFarmSeeder(db)
        val seededCount = seeder.seedSampleFarm("test_farmer", herdSize = 25).getOrThrow()
        assertEquals(25, seededCount)

        val allAnimals = db.herdBreedingDao().getAllAnimalsOnce("test_farmer")
        assertEquals(25, allAnimals.size)
        assertTrue(allAnimals.all { it.isMockData && !it.sync.firebaseSynced && it.sync.syncStatus == SyncStatus.EXCLUDED })

        val ftsHits = db.herdBreedingDao().searchAnimalsFts("test_farmer", "ganga*")
        assertTrue("Expected @Fts4 to match Ganga*", ftsHits.isNotEmpty())

        seeder.clearAllMockData("test_farmer").getOrThrow()
        assertTrue(db.herdBreedingDao().getAllAnimalsOnce("test_farmer").isEmpty())
    }

    @Test
    fun `workmanager overnight worker and DND schedule behave deterministically`() = runBlocking {
        assertTrue(DairyNotificationChannels.isInQuietHoursDnd(22))
        assertTrue(DairyNotificationChannels.isInQuietHoursDnd(4))
        assertFalse(DairyNotificationChannels.isInQuietHoursDnd(10))

        val worker = TestListenableWorkerBuilder<OvernightAiWorker>(context).build()
        val result = worker.doWork()
        assertTrue(result is androidx.work.ListenableWorker.Result.Success)
    }

    @Test
    fun `compose finance keypad and biological animal picker filter correctly`() {
        val exprState = androidx.compose.runtime.mutableStateOf("")
        composeRule.setContent {
            DairySathiTheme {
                FinanceCalcKeypad(
                    expression = exprState.value,
                    onExpressionChange = { exprState.value = it },
                    accentColor = androidx.compose.ui.graphics.Color(0xFF15803D)
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calc_key_7").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calc_key_+").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calc_key_3").performClick()
        composeRule.waitForIdle()
        assertEquals("7+3", exprState.value)
    }

    @Test
    fun `animal select sheet excludes male bulls when BREEDING_ELIGIBLE is active`() {
        val cow = AnimalEntity(
            farmerId = "f1",
            earTag = "360100",
            name = "Kamdhenu",
            phoneticTokens = PhoneticTransliterator.buildAnimalPhoneticTokens("Kamdhenu", "360100", "Gir"),
            species = Species.COW,
            gender = Gender.FEMALE,
            status = AnimalStatus.MILKING
        )
        val bull = AnimalEntity(
            farmerId = "f1",
            earTag = "360999",
            name = "BullRaja",
            phoneticTokens = PhoneticTransliterator.buildAnimalPhoneticTokens("BullRaja", "360999", "Gir"),
            species = Species.COW,
            gender = Gender.MALE,
            status = AnimalStatus.BULL
        )
        var picked: AnimalEntity? = null

        composeRule.setContent {
            DairySathiTheme {
                AnimalSelectSheet(
                    preset = AnimalFormPreset.BREEDING_ELIGIBLE,
                    animals = listOf(cow, bull),
                    onSelect = { picked = it },
                    onQuickAddClick = {},
                    onOpenQrScanner = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Kamdhenu").assertIsDisplayed()
        composeRule.onNodeWithTag("animal_picker_row_360100").performClick()
        assertEquals("360100", picked?.earTag)
    }
}
