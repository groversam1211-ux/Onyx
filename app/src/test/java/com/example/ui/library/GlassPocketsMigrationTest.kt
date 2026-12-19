package com.example.ui.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.NocturnePrefs
import com.example.model.CleanListFolderStyle
import com.example.model.FolioFolderStyle
import com.example.model.FolderViewMode
import com.example.model.GlassPocketsFolderStyle
import org.junit.Assert.assertEquals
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
                FolioFolderStyle.CRYSTAL to "Crystal"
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
        assertEquals(FolioFolderStyle.CRYSTAL, FolioFolderStyle.fromPersistedName("CRYSTAL"))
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
}
