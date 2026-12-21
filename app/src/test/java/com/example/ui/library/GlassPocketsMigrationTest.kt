package com.example.ui.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.NocturnePrefs
import com.example.model.CleanListFolderStyle
import com.example.model.FolioFolderStyle
import com.example.model.FolderViewMode
import com.example.model.GlassPocketsFolderStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GlassPocketsMigrationTest {

    @Test
    fun folderLayoutEntriesAndLabelsMatchSpec() {
        assertEquals(
            listOf(
                FolderViewMode.CLEAN_LIST to "Clean List",
                FolderViewMode.COMPACT_LIST to "Compact List",
                FolderViewMode.GLASS_POCKETS to "Glass Pockets",
                FolderViewMode.FOLIO to "Folio"
            ),
            FolderViewMode.entries.map { it to it.label }
        )
        assertEquals(
            listOf(
                CleanListFolderStyle.SNUG to "Snug",
                CleanListFolderStyle.BALANCED to "Balanced",
                CleanListFolderStyle.CINEMA to "Cinema"
            ),
            CleanListFolderStyle.entries.map { it to it.label }
        )
        assertEquals(
            listOf(
                GlassPocketsFolderStyle.FANNED to "Fanned",
                GlassPocketsFolderStyle.FROSTED to "Frosted",
                GlassPocketsFolderStyle.SLEEVE to "Sleeve"
            ),
            GlassPocketsFolderStyle.entries.map { it to it.label }
        )
        assertEquals(
            listOf(
                FolioFolderStyle.CLASSIC to "Classic",
                FolioFolderStyle.MINI to "Mini",
                FolioFolderStyle.SLEEVE to "Sleeve"
            ),
            FolioFolderStyle.entries.map { it to it.label }
        )
    }

    @Test
    fun fromPersistedNameMigratesLegacyStylesSafely() {
        assertEquals(GlassPocketsFolderStyle.FANNED, GlassPocketsFolderStyle.fromPersistedName("FANNED"))
        assertEquals(GlassPocketsFolderStyle.FROSTED, GlassPocketsFolderStyle.fromPersistedName("STACKED"))
        assertEquals(GlassPocketsFolderStyle.FROSTED, GlassPocketsFolderStyle.fromPersistedName("FROSTED"))
        assertEquals(GlassPocketsFolderStyle.SLEEVE, GlassPocketsFolderStyle.fromPersistedName("SLEEVE"))
        assertEquals(GlassPocketsFolderStyle.FANNED, GlassPocketsFolderStyle.fromPersistedName("TABBED"))
        assertEquals(GlassPocketsFolderStyle.FANNED, GlassPocketsFolderStyle.fromPersistedName("UNKNOWN_STYLE"))
        assertEquals(GlassPocketsFolderStyle.FANNED, GlassPocketsFolderStyle.fromPersistedName(null))

        assertEquals(FolioFolderStyle.CLASSIC, FolioFolderStyle.fromPersistedName("CLASSIC"))
        assertEquals(FolioFolderStyle.MINI, FolioFolderStyle.fromPersistedName("MINI"))
        assertEquals(FolioFolderStyle.MINI, FolioFolderStyle.fromPersistedName("THREE_COLUMN"))
        assertEquals(FolioFolderStyle.SLEEVE, FolioFolderStyle.fromPersistedName("SLEEVE"))
        assertEquals(FolioFolderStyle.SLEEVE, FolioFolderStyle.fromPersistedName("CRYSTAL"))
        assertEquals(FolioFolderStyle.CLASSIC, FolioFolderStyle.fromPersistedName("UNKNOWN"))
        assertEquals(FolioFolderStyle.CLASSIC, FolioFolderStyle.fromPersistedName(null))
    }

    @Test
    fun nocturnePrefsMigratesLegacyTabsAndStylesAtomically() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawPrefs = context.getSharedPreferences("nocturne_prefs", Context.MODE_PRIVATE)
        val prefs = NocturnePrefs(context)

        // Saved Cinema Cards -> Clean List + Cinema
        rawPrefs.edit()
            .clear()
            .putString("folder_view_mode", "CINEMA_CARDS")
            .putString("folder_style_cinema_cards", "POSTER")
            .commit()
        assertEquals(FolderViewMode.CLEAN_LIST, prefs.folderViewMode)
        assertEquals(CleanListFolderStyle.CINEMA, prefs.cleanListFolderStyle)
        assertEquals("CLEAN_LIST", rawPrefs.getString("folder_view_mode", null))
        assertEquals("CINEMA", rawPrefs.getString("folder_style_clean_list", null))

        // Saved Clean List + Showcase -> Clean List + Cinema
        rawPrefs.edit()
            .clear()
            .putString("folder_view_mode", "CLEAN_LIST")
            .putString("folder_style_clean_list", "SHOWCASE")
            .commit()
        assertEquals(FolderViewMode.CLEAN_LIST, prefs.folderViewMode)
        assertEquals(CleanListFolderStyle.CINEMA, prefs.cleanListFolderStyle)
        assertEquals("CINEMA", rawPrefs.getString("folder_style_clean_list", null))

        // Saved Glass Pockets + Tabbed -> Folio + Classic (and resets glass pockets safely)
        rawPrefs.edit()
            .clear()
            .putString("folder_view_mode", "GLASS_POCKETS")
            .putString("folder_style_glass_pockets", "TABBED")
            .commit()
        assertEquals(FolderViewMode.FOLIO, prefs.folderViewMode)
        assertEquals(FolioFolderStyle.CLASSIC, prefs.folioFolderStyle)
        assertEquals(GlassPocketsFolderStyle.FANNED, prefs.glassPocketsFolderStyle)
        assertEquals("FOLIO", rawPrefs.getString("folder_view_mode", null))
        assertEquals("CLASSIC", rawPrefs.getString("folder_style_folio", null))
        assertEquals("FANNED", rawPrefs.getString("folder_style_glass_pockets", null))

        // Legacy Glass Pockets + Stacked -> Glass Pockets + Frosted
        rawPrefs.edit()
            .clear()
            .putString("folder_view_mode", "GLASS_POCKETS")
            .putString("folder_style_glass_pockets", "STACKED")
            .commit()
        assertEquals(FolderViewMode.GLASS_POCKETS, prefs.folderViewMode)
        assertEquals(GlassPocketsFolderStyle.FROSTED, prefs.glassPocketsFolderStyle)
        assertEquals("FROSTED", rawPrefs.getString("folder_style_glass_pockets", null))

        // Legacy Glass Pockets + 3-Column -> Folio + Mini
        rawPrefs.edit()
            .clear()
            .putString("folder_view_mode", "GLASS_POCKETS")
            .putString("folder_style_glass_pockets", "THREE_COLUMN")
            .commit()
        assertEquals(FolderViewMode.FOLIO, prefs.folderViewMode)
        assertEquals(FolioFolderStyle.MINI, prefs.folioFolderStyle)
        assertEquals(GlassPocketsFolderStyle.FANNED, prefs.glassPocketsFolderStyle)

        // Legacy Folio Crystal -> Folio Sleeve
        rawPrefs.edit()
            .clear()
            .putString("folder_view_mode", "FOLIO")
            .putString("folder_style_folio", "CRYSTAL")
            .commit()
        assertEquals(FolderViewMode.FOLIO, prefs.folderViewMode)
        assertEquals(FolioFolderStyle.SLEEVE, prefs.folioFolderStyle)
        assertEquals("SLEEVE", rawPrefs.getString("folder_style_folio", null))

        // Unknown values fall back cleanly without crashing
        rawPrefs.edit()
            .clear()
            .putString("folder_view_mode", "GARBAGE_TAB")
            .putString("folder_style_clean_list", "GARBAGE_CLEAN")
            .putString("folder_style_glass_pockets", "GARBAGE_GLASS")
            .putString("folder_style_folio", "GARBAGE_FOLIO")
            .commit()
        assertEquals(FolderViewMode.CLEAN_LIST, prefs.folderViewMode)
        assertEquals(CleanListFolderStyle.BALANCED, prefs.cleanListFolderStyle)
        assertEquals(GlassPocketsFolderStyle.FANNED, prefs.glassPocketsFolderStyle)
        assertEquals(FolioFolderStyle.CLASSIC, prefs.folioFolderStyle)
    }

    @Test
    fun folioSleevePosesAreDeterministicBoundedAndAntiPattern() {
        val sampleA1 = computeFolioSleevePoses("/storage/emulated/0/Movies/SciFi", "b1")
        val sampleA2 = computeFolioSleevePoses("/storage/emulated/0/Movies/SciFi", "b1")
        assertEquals(sampleA1, sampleA2)

        val sampleB = computeFolioSleevePoses("/storage/emulated/0/Movies/SciFi2", "b2")
        assertNotEquals(sampleA1, sampleB)

        var sameLeanBackMidCount = 0
        var nonStaircaseCount = 0
        var negativeFrontCount = 0
        var positiveFrontCount = 0

        for (i in 0 until 40) {
            val poses = computeFolioSleevePoses("/storage/emulated/0/Movies/Folder_$i", "bucket_$i")
            listOf(poses.back, poses.middle, poses.front).forEach { pose ->
                assertTrue("rotationDeg out of range: ${pose.rotationDeg}", pose.rotationDeg in -6.5f..6.5f)
                assertTrue("offsetXDp out of range: ${pose.offsetXDp}", pose.offsetXDp in -9.0f..9.0f)
                assertTrue("widthFraction out of range: ${pose.widthFraction}", pose.widthFraction in 0.84f..0.94f)
                assertTrue("topPeekDp unsafe: ${pose.topPeekDp}", pose.topPeekDp in 7f..30f)
                assertTrue("pressLiftDp should lift upward: ${pose.pressLiftDp}", pose.pressLiftDp < 0f)
            }
            if ((poses.back.rotationDeg >= 0f) == (poses.middle.rotationDeg >= 0f)) {
                sameLeanBackMidCount++
            }
            if (poses.front.topPeekDp < poses.middle.topPeekDp || poses.middle.topPeekDp < poses.back.topPeekDp) {
                nonStaircaseCount++
            }
            if (poses.front.rotationDeg < 0f) negativeFrontCount++ else positiveFrontCount++
        }

        // Verify true anti-pattern variety: not forced alternating and not rigid staircase
        assertTrue("Expected some folders with same-direction back/middle lean, got $sameLeanBackMidCount", sameLeanBackMidCount > 4)
        assertTrue("Expected non-staircase peek heights across folders, got $nonStaircaseCount", nonStaircaseCount > 4)
        assertTrue("Expected both negative and positive front tilts", negativeFrontCount > 5 && positiveFrontCount > 5)
    }
}
