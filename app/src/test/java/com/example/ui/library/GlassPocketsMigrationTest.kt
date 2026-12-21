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
                CleanListFolderStyle.SLEEVE to "Sleeve"
            ),
            CleanListFolderStyle.entries.map { it to it.label }
        )
        assertEquals(
            listOf(
                GlassPocketsFolderStyle.FANNED to "Fanned",
                GlassPocketsFolderStyle.FROSTED to "Frosted",
                GlassPocketsFolderStyle.UNBOUND to "Unbound"
            ),
            GlassPocketsFolderStyle.entries.map { it to it.label }
        )
        assertEquals(
            listOf(
                FolioFolderStyle.CLASSIC to "Classic",
                FolioFolderStyle.MINI to "Mini",
                FolioFolderStyle.UNBOUND to "Unbound"
            ),
            FolioFolderStyle.entries.map { it to it.label }
        )
    }

    @Test
    fun fromPersistedNameMigratesLegacyStylesSafely() {
        assertEquals(CleanListFolderStyle.SNUG, CleanListFolderStyle.fromPersistedName("SNUG"))
        assertEquals(CleanListFolderStyle.BALANCED, CleanListFolderStyle.fromPersistedName("BALANCED"))
        assertEquals(CleanListFolderStyle.SLEEVE, CleanListFolderStyle.fromPersistedName("SLEEVE"))
        assertEquals(CleanListFolderStyle.BALANCED, CleanListFolderStyle.fromPersistedName("CINEMA"))
        assertEquals(CleanListFolderStyle.BALANCED, CleanListFolderStyle.fromPersistedName("SHOWCASE"))
        assertEquals(CleanListFolderStyle.BALANCED, CleanListFolderStyle.fromPersistedName("UNKNOWN"))
        assertEquals(CleanListFolderStyle.BALANCED, CleanListFolderStyle.fromPersistedName(null))

        assertEquals(GlassPocketsFolderStyle.FANNED, GlassPocketsFolderStyle.fromPersistedName("FANNED"))
        assertEquals(GlassPocketsFolderStyle.FROSTED, GlassPocketsFolderStyle.fromPersistedName("STACKED"))
        assertEquals(GlassPocketsFolderStyle.FROSTED, GlassPocketsFolderStyle.fromPersistedName("FROSTED"))
        assertEquals(GlassPocketsFolderStyle.UNBOUND, GlassPocketsFolderStyle.fromPersistedName("UNBOUND"))
        assertEquals(GlassPocketsFolderStyle.UNBOUND, GlassPocketsFolderStyle.fromPersistedName("SLEEVE"))
        assertEquals(GlassPocketsFolderStyle.FANNED, GlassPocketsFolderStyle.fromPersistedName("TABBED"))
        assertEquals(GlassPocketsFolderStyle.FANNED, GlassPocketsFolderStyle.fromPersistedName("UNKNOWN_STYLE"))
        assertEquals(GlassPocketsFolderStyle.FANNED, GlassPocketsFolderStyle.fromPersistedName(null))

        assertEquals(FolioFolderStyle.CLASSIC, FolioFolderStyle.fromPersistedName("CLASSIC"))
        assertEquals(FolioFolderStyle.MINI, FolioFolderStyle.fromPersistedName("MINI"))
        assertEquals(FolioFolderStyle.MINI, FolioFolderStyle.fromPersistedName("THREE_COLUMN"))
        assertEquals(FolioFolderStyle.UNBOUND, FolioFolderStyle.fromPersistedName("UNBOUND"))
        assertEquals(FolioFolderStyle.UNBOUND, FolioFolderStyle.fromPersistedName("SLEEVE"))
        assertEquals(FolioFolderStyle.UNBOUND, FolioFolderStyle.fromPersistedName("CRYSTAL"))
        assertEquals(FolioFolderStyle.CLASSIC, FolioFolderStyle.fromPersistedName("UNKNOWN"))
        assertEquals(FolioFolderStyle.CLASSIC, FolioFolderStyle.fromPersistedName(null))
    }

    @Test
    fun nocturnePrefsMigratesLegacyTabsAndStylesAtomically() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawPrefs = context.getSharedPreferences("nocturne_prefs", Context.MODE_PRIVATE)
        val prefs = NocturnePrefs(context)

        // Saved Cinema Cards -> Clean List + Balanced
        rawPrefs.edit()
            .clear()
            .putString("folder_view_mode", "CINEMA_CARDS")
            .putString("folder_style_cinema_cards", "POSTER")
            .commit()
        assertEquals(FolderViewMode.CLEAN_LIST, prefs.folderViewMode)
        assertEquals(CleanListFolderStyle.BALANCED, prefs.cleanListFolderStyle)
        assertEquals("CLEAN_LIST", rawPrefs.getString("folder_view_mode", null))
        assertEquals("BALANCED", rawPrefs.getString("folder_style_clean_list", null))

        // Saved Clean List + Showcase / Cinema -> Clean List + Balanced
        rawPrefs.edit()
            .clear()
            .putString("folder_view_mode", "CLEAN_LIST")
            .putString("folder_style_clean_list", "SHOWCASE")
            .commit()
        assertEquals(FolderViewMode.CLEAN_LIST, prefs.folderViewMode)
        assertEquals(CleanListFolderStyle.BALANCED, prefs.cleanListFolderStyle)
        assertEquals("BALANCED", rawPrefs.getString("folder_style_clean_list", null))

        rawPrefs.edit()
            .clear()
            .putString("folder_view_mode", "CLEAN_LIST")
            .putString("folder_style_clean_list", "CINEMA")
            .commit()
        assertEquals(FolderViewMode.CLEAN_LIST, prefs.folderViewMode)
        assertEquals(CleanListFolderStyle.BALANCED, prefs.cleanListFolderStyle)
        assertEquals("BALANCED", rawPrefs.getString("folder_style_clean_list", null))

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

        // Legacy Glass Pockets + Sleeve -> Glass Pockets + Unbound
        rawPrefs.edit()
            .clear()
            .putString("folder_view_mode", "GLASS_POCKETS")
            .putString("folder_style_glass_pockets", "SLEEVE")
            .commit()
        assertEquals(FolderViewMode.GLASS_POCKETS, prefs.folderViewMode)
        assertEquals(GlassPocketsFolderStyle.UNBOUND, prefs.glassPocketsFolderStyle)
        assertEquals("UNBOUND", rawPrefs.getString("folder_style_glass_pockets", null))

        // Legacy Glass Pockets + 3-Column -> Folio + Mini
        rawPrefs.edit()
            .clear()
            .putString("folder_view_mode", "GLASS_POCKETS")
            .putString("folder_style_glass_pockets", "THREE_COLUMN")
            .commit()
        assertEquals(FolderViewMode.FOLIO, prefs.folderViewMode)
        assertEquals(FolioFolderStyle.MINI, prefs.folioFolderStyle)
        assertEquals(GlassPocketsFolderStyle.FANNED, prefs.glassPocketsFolderStyle)

        // Legacy Folio Crystal / Sleeve -> Folio Unbound
        rawPrefs.edit()
            .clear()
            .putString("folder_view_mode", "FOLIO")
            .putString("folder_style_folio", "CRYSTAL")
            .commit()
        assertEquals(FolderViewMode.FOLIO, prefs.folderViewMode)
        assertEquals(FolioFolderStyle.UNBOUND, prefs.folioFolderStyle)
        assertEquals("UNBOUND", rawPrefs.getString("folder_style_folio", null))

        rawPrefs.edit()
            .clear()
            .putString("folder_view_mode", "FOLIO")
            .putString("folder_style_folio", "SLEEVE")
            .commit()
        assertEquals(FolderViewMode.FOLIO, prefs.folderViewMode)
        assertEquals(FolioFolderStyle.UNBOUND, prefs.folioFolderStyle)
        assertEquals("UNBOUND", rawPrefs.getString("folder_style_folio", null))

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
        var wholeNegativeCount = 0
        var wholePositiveCount = 0
        var sameWholeLeanAdjacentCount = 0
        var prevWholeRotation: Float? = null

        for (i in 0 until 40) {
            val poses = computeFolioSleevePoses("/storage/emulated/0/Movies/Folder_$i", "bucket_$i")
            val whole = poses.whole
            assertTrue("whole.rotationDeg out of range: ${whole.rotationDeg}", whole.rotationDeg in -3.6f..3.6f)
            assertTrue(
                "whole.rotationDeg should avoid near-zero dead zone: ${whole.rotationDeg}",
                kotlin.math.abs(whole.rotationDeg) >= 0.7f
            )
            assertTrue("whole.offsetYDp out of range: ${whole.offsetYDp}", whole.offsetYDp in -6.0f..14.0f)
            assertTrue("whole.offsetXDp out of range: ${whole.offsetXDp}", whole.offsetXDp in -5.0f..5.0f)
            assertTrue("whole.scale out of range: ${whole.scale}", whole.scale in 0.96f..1.0f)
            assertTrue("whole.widthFraction out of range: ${whole.widthFraction}", whole.widthFraction in 0.44f..0.525f)
            assertTrue("whole.heightFactor out of range: ${whole.heightFactor}", whole.heightFactor in 0.93f..1.07f)
            if (whole.rotationDeg < 0f) wholeNegativeCount++ else wholePositiveCount++
            if (prevWholeRotation != null && (prevWholeRotation >= 0f) == (whole.rotationDeg >= 0f)) {
                sameWholeLeanAdjacentCount++
            }
            prevWholeRotation = whole.rotationDeg

            listOf(poses.back, poses.middle, poses.front).forEach { pose ->
                assertTrue("rotationDeg out of harmonized range: ${pose.rotationDeg}", pose.rotationDeg in -3.5f..3.5f)
                assertTrue("offsetXDp out of range: ${pose.offsetXDp}", pose.offsetXDp in -9.0f..9.0f)
                assertTrue("widthFraction out of range: ${pose.widthFraction}", pose.widthFraction in 0.84f..0.94f)
                assertTrue("topPeekDp unsafe: ${pose.topPeekDp}", pose.topPeekDp in 3f..25f)
                assertTrue("pressLiftDp should lift upward: ${pose.pressLiftDp}", pose.pressLiftDp < 0f)
                assertTrue("openScaleDelta out of range: ${pose.openScaleDelta}", pose.openScaleDelta in 0.02f..0.04f)
                assertTrue("openDriftXDp magnitude out of range: ${pose.openDriftXDp}", kotlin.math.abs(pose.openDriftXDp) in 3.0f..6.0f)
                assertTrue("openTiltDeltaDeg magnitude out of range: ${pose.openTiltDeltaDeg}", kotlin.math.abs(pose.openTiltDeltaDeg) in 1.8f..3.2f)
                assertTrue("singleOpenLiftDp out of range: ${pose.singleOpenLiftDp}", pose.singleOpenLiftDp in -14f..-10f)
            }
            assertTrue("back openLiftDp out of range: ${poses.back.openLiftDp}", poses.back.openLiftDp in -23f..-18f)
            assertTrue("middle openLiftDp out of range: ${poses.middle.openLiftDp}", poses.middle.openLiftDp in -17f..-13f)
            assertTrue("front openLiftDp out of range: ${poses.front.openLiftDp}", poses.front.openLiftDp in -11f..-8f)
            if ((poses.back.rotationDeg >= 0f) == (poses.middle.rotationDeg >= 0f)) {
                sameLeanBackMidCount++
            }
            if (poses.front.topPeekDp < poses.middle.topPeekDp || poses.middle.topPeekDp < poses.back.topPeekDp) {
                nonStaircaseCount++
            }
            if (poses.front.rotationDeg < 0f) negativeFrontCount++ else positiveFrontCount++
        }

        // Verify true anti-pattern variety: neither inner cards nor whole folders alternate predictably
        assertTrue("Expected both negative and positive whole-folder tilts", wholeNegativeCount > 5 && wholePositiveCount > 5)
        assertTrue("Expected adjacent folders leaning the same direction sometimes, got $sameWholeLeanAdjacentCount", sameWholeLeanAdjacentCount > 4)
        assertTrue("Expected some folders with same-direction back/middle lean, got $sameLeanBackMidCount", sameLeanBackMidCount > 4)
        assertTrue("Expected non-staircase peek heights across folders, got $nonStaircaseCount", nonStaircaseCount > 4)
        assertTrue("Expected both negative and positive front tilts", negativeFrontCount > 5 && positiveFrontCount > 5)
    }

    @Test
    fun folioSleeveScatterRowsRespectCompositionOverlapAndSafetyBounds() {
        var overlapCount = 0
        var tightCount = 0
        var looseCount = 0
        var leftOnTopOverlap = 0
        var rightOnTopOverlap = 0

        for (i in 0 until 120) {
            val leftPath = "/storage/emulated/0/Movies/Row_${i}_A"
            val rightPath = "/storage/emulated/0/Movies/Row_${i}_B"
            val leftPose = computeFolioSleevePoses(leftPath, "b_${i}_a").whole
            val rightPose = computeFolioSleevePoses(rightPath, "b_${i}_b").whole
            val spec = computeFolioSleeveRowLayout(
                rowWidthDp = 360f,
                density = 2.75f,
                leftFolderKey = leftPath,
                leftBucketId = "b_${i}_a",
                leftPose = leftPose,
                rightFolderKey = rightPath,
                rightBucketId = "b_${i}_b",
                rightPose = rightPose
            )
            assertEquals(2, spec.items.size)
            assertTrue("minEdgeInsetDp < 6.dp: ${spec.minEdgeInsetDp}", spec.minEdgeInsetDp >= 6.0f)
            when (spec.kind) {
                FolioSleeveRowKind.OVERLAP -> {
                    overlapCount++
                    assertTrue("overlap out of 4..11dp: ${spec.horizontalOverlapDp}", spec.horizontalOverlapDp in 3.9f..11.1f)
                    assertTrue("stagger on overlap must be 20..30dp: ${spec.verticalStaggerDp}", spec.verticalStaggerDp in 20.0f..30.0f)
                    val l = spec.items[0]
                    val r = spec.items[1]
                    if (l.zIndex > r.zIndex) {
                        leftOnTopOverlap++
                        assertTrue("Lower sleeve should sit in front on overlap", l.yPx > r.yPx)
                    } else {
                        rightOnTopOverlap++
                        assertTrue("Lower sleeve should sit in front on overlap", r.yPx > l.yPx)
                    }
                }
                FolioSleeveRowKind.TIGHT_CLUSTER -> {
                    tightCount++
                    val gapDp = -spec.horizontalOverlapDp
                    assertTrue("tight gap out of 4..10dp: $gapDp", gapDp in 3.9f..10.1f)
                    assertTrue("tight stagger out of 11..25dp: ${spec.verticalStaggerDp}", spec.verticalStaggerDp in 10.9f..25.1f)
                }
                FolioSleeveRowKind.LOOSE -> {
                    looseCount++
                    val gapDp = -spec.horizontalOverlapDp
                    assertTrue("loose gap out of 12..18dp: $gapDp", gapDp in 11.9f..18.1f)
                    assertTrue("loose stagger out of 7..22dp: ${spec.verticalStaggerDp}", spec.verticalStaggerDp in 6.9f..22.1f)
                }
                FolioSleeveRowKind.SINGLE -> error("Expected pair row")
            }
        }
        assertTrue("Expected mix of OVERLAP ($overlapCount), TIGHT ($tightCount), LOOSE ($looseCount)",
            overlapCount in 25..70 && tightCount in 20..65 && looseCount in 12..55)
        assertTrue("Expected non-patterned z-order on overlap rows ($leftOnTopOverlap vs $rightOnTopOverlap)",
            leftOnTopOverlap > 5 && rightOnTopOverlap > 5)

        // Odd last folder stays organically inside safe margins
        val singlePose = computeFolioSleevePoses("/storage/emulated/0/Movies/LastOdd", "odd1").whole
        val singleSpec = computeFolioSleeveRowLayout(
            rowWidthDp = 360f,
            density = 2.75f,
            leftFolderKey = "/storage/emulated/0/Movies/LastOdd",
            leftBucketId = "odd1",
            leftPose = singlePose
        )
        assertEquals(FolioSleeveRowKind.SINGLE, singleSpec.kind)
        assertEquals(1, singleSpec.items.size)
        assertTrue("single minEdgeInsetDp < 6.dp: ${singleSpec.minEdgeInsetDp}", singleSpec.minEdgeInsetDp >= 6.0f)
    }

    @Test
    fun glassAndFolioUnboundDomainsProduceDistinctLayouts() {
        assertNotEquals(GLASS_UNBOUND_SALT, FOLIO_UNBOUND_SALT)
        var diffPoseCount = 0
        var diffRowKindCount = 0
        var diffZOrderCount = 0

        for (i in 0 until 40) {
            val leftPath = "/storage/emulated/0/Movies/Unbound_${i}_A"
            val rightPath = "/storage/emulated/0/Movies/Unbound_${i}_B"
            val leftGlass = computeFolioSleevePoses(leftPath, "b_${i}_a", GLASS_UNBOUND_SALT)
            val leftFolio = computeFolioSleevePoses(leftPath, "b_${i}_a", FOLIO_UNBOUND_SALT)
            val rightGlass = computeFolioSleevePoses(rightPath, "b_${i}_b", GLASS_UNBOUND_SALT)
            val rightFolio = computeFolioSleevePoses(rightPath, "b_${i}_b", FOLIO_UNBOUND_SALT)

            if (leftGlass != leftFolio) diffPoseCount++

            val glassRow = computeFolioSleeveRowLayout(
                rowWidthDp = 360f,
                density = 2.75f,
                leftFolderKey = leftPath,
                leftBucketId = "b_${i}_a",
                leftPose = leftGlass.whole,
                rightFolderKey = rightPath,
                rightBucketId = "b_${i}_b",
                rightPose = rightGlass.whole,
                domainSalt = GLASS_UNBOUND_SALT
            )
            val folioRow = computeFolioSleeveRowLayout(
                rowWidthDp = 360f,
                density = 2.75f,
                leftFolderKey = leftPath,
                leftBucketId = "b_${i}_a",
                leftPose = leftFolio.whole,
                rightFolderKey = rightPath,
                rightBucketId = "b_${i}_b",
                rightPose = rightFolio.whole,
                domainSalt = FOLIO_UNBOUND_SALT
            )
            assertNotEquals(glassRow, folioRow)
            if (glassRow.kind != folioRow.kind) diffRowKindCount++
            if (glassRow.items[0].zIndex != folioRow.items[0].zIndex) diffZOrderCount++
        }

        assertEquals(40, diffPoseCount)
        assertTrue("Expected distinct row kinds across domains, got $diffRowKindCount", diffRowKindCount >= 10)
        assertTrue("Expected distinct z-orders across domains, got $diffZOrderCount", diffZOrderCount >= 8)
    }
}
