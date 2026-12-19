package com.example.ui.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.NocturnePrefs
import com.example.model.GlassPocketsFolderStyle
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GlassPocketsMigrationTest {

    @Test
    fun glassPocketsEntriesAndLabelsMatchSpec() {
        assertEquals(
            listOf(
                GlassPocketsFolderStyle.FANNED to "Fanned",
                GlassPocketsFolderStyle.FROSTED to "Frosted",
                GlassPocketsFolderStyle.TABBED to "Tabbed"
            ),
            GlassPocketsFolderStyle.entries.map { it to it.label }
        )
    }

    @Test
    fun fromPersistedNameMigratesLegacyStylesSafely() {
        assertEquals(GlassPocketsFolderStyle.FANNED, GlassPocketsFolderStyle.fromPersistedName("FANNED"))
        assertEquals(GlassPocketsFolderStyle.FROSTED, GlassPocketsFolderStyle.fromPersistedName("STACKED"))
        assertEquals(GlassPocketsFolderStyle.FROSTED, GlassPocketsFolderStyle.fromPersistedName("FROSTED"))
        assertEquals(GlassPocketsFolderStyle.TABBED, GlassPocketsFolderStyle.fromPersistedName("THREE_COLUMN"))
        assertEquals(GlassPocketsFolderStyle.TABBED, GlassPocketsFolderStyle.fromPersistedName("TABBED"))
        assertEquals(GlassPocketsFolderStyle.FANNED, GlassPocketsFolderStyle.fromPersistedName("UNKNOWN_STYLE"))
        assertEquals(GlassPocketsFolderStyle.FANNED, GlassPocketsFolderStyle.fromPersistedName(null))
    }

    @Test
    fun nocturnePrefsMigratesStackedAndThreeColumnWithoutCrashing() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawPrefs = context.getSharedPreferences("nocturne_prefs", Context.MODE_PRIVATE)
        val prefs = NocturnePrefs(context)

        rawPrefs.edit().putString("folder_style_glass_pockets", "STACKED").commit()
        assertEquals(GlassPocketsFolderStyle.FROSTED, prefs.glassPocketsFolderStyle)
        assertEquals("FROSTED", rawPrefs.getString("folder_style_glass_pockets", null))

        rawPrefs.edit().putString("folder_style_glass_pockets", "THREE_COLUMN").commit()
        assertEquals(GlassPocketsFolderStyle.TABBED, prefs.glassPocketsFolderStyle)
        assertEquals("TABBED", rawPrefs.getString("folder_style_glass_pockets", null))

        rawPrefs.edit().putString("folder_style_glass_pockets", "GARBAGE").commit()
        assertEquals(GlassPocketsFolderStyle.FANNED, prefs.glassPocketsFolderStyle)
        assertEquals("FANNED", rawPrefs.getString("folder_style_glass_pockets", null))
    }
}
