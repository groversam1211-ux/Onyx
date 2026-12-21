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
                assertTrue("openScaleDelta out of range: ${pose.openScaleDelta}", pose.openScaleDelta in 0.03f..0.04f)
                assertTrue("singleOpenLiftDp out of range: ${pose.singleOpenLiftDp}", pose.singleOpenLiftDp in -18f..-14f)
            }
            assertTrue("back openLiftDp out of -34..-28dp: ${poses.back.openLiftDp}", poses.back.openLiftDp in -34f..-28f)
            assertTrue("middle openLiftDp out of -27..-21dp: ${poses.middle.openLiftDp}", poses.middle.openLiftDp in -27f..-21f)
            assertTrue("front openLiftDp out of -18..-14dp: ${poses.front.openLiftDp}", poses.front.openLiftDp in -18f..-14f)
            assertTrue("back openTiltDeltaDeg out of 5.5..9.5deg: ${poses.back.openTiltDeltaDeg}", kotlin.math.abs(poses.back.openTiltDeltaDeg) in 5.5f..9.5f)
            assertTrue("middle openTiltDeltaDeg out of 5.5..9.5deg: ${poses.middle.openTiltDeltaDeg}", kotlin.math.abs(poses.middle.openTiltDeltaDeg) in 5.5f..9.5f)
            assertTrue("front openTiltDeltaDeg out of 1.8..3.8deg: ${poses.front.openTiltDeltaDeg}", kotlin.math.abs(poses.front.openTiltDeltaDeg) in 1.8f..3.8f)
            assertTrue("back & middle should splay asymmetrically to opposite sides", poses.back.openTiltDeltaDeg * poses.middle.openTiltDeltaDeg < 0f)
            assertTrue("back openDriftXDp out of 8.5..13dp: ${poses.back.openDriftXDp}", kotlin.math.abs(poses.back.openDriftXDp) in 8.5f..13.0f)
            assertTrue("middle openDriftXDp out of 6.5..11.5dp: ${poses.middle.openDriftXDp}", kotlin.math.abs(poses.middle.openDriftXDp) in 6.5f..11.5f)
            assertTrue("front openDriftXDp out of 1.5..4.5dp: ${poses.front.openDriftXDp}", kotlin.math.abs(poses.front.openDriftXDp) in 1.5f..4.5f)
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
        val rowCount = 120
        val density = 2.75f
        val glassRowKeys = (0 until rowCount).map { i ->
            "/storage/emulated/0/Movies/Row_${i}_A|/storage/emulated/0/Movies/Row_${i}_B" to "b_${i}_a|b_${i}_b"
        }
        val allowOverlaps = computeUnboundRowOverlapAllowList(glassRowKeys, GLASS_UNBOUND_SALT)
        var consecutiveOverlaps = 0
        var maxConsecutiveOverlaps = 0
        var glassOverlapCount = 0
        var glassTightCount = 0
        var glassLooseCount = 0
        var glassRowHeightSum = 0L

        for (i in 0 until rowCount) {
            val leftPath = "/storage/emulated/0/Movies/Row_${i}_A"
            val rightPath = "/storage/emulated/0/Movies/Row_${i}_B"
            val leftPose = computeFolioSleevePoses(leftPath, "b_${i}_a", GLASS_UNBOUND_SALT).whole
            val rightPose = computeFolioSleevePoses(rightPath, "b_${i}_b", GLASS_UNBOUND_SALT).whole
            val spec = computeFolioSleeveRowLayout(
                rowWidthDp = 360f,
                density = density,
                leftFolderKey = leftPath,
                leftBucketId = "b_${i}_a",
                leftPose = leftPose,
                rightFolderKey = rightPath,
                rightBucketId = "b_${i}_b",
                rightPose = rightPose,
                domainSalt = GLASS_UNBOUND_SALT,
                allowOverlap = allowOverlaps[i]
            )
            assertEquals(2, spec.items.size)
            assertTrue("minEdgeInsetDp < 6.dp: ${spec.minEdgeInsetDp}", spec.minEdgeInsetDp >= 6.0f)
            glassRowHeightSum += spec.rowHeightPx

            val l = spec.items[0]
            val r = spec.items[1]
            val wLDp = l.widthPx / density
            val hLDp = l.heightPx / density
            val wRDp = r.widthPx / density
            val hRDp = r.heightPx / density
            val overXL = rotationOverhangXDp(wLDp, hLDp, leftPose.rotationDeg)
            val overXR = rotationOverhangXDp(wRDp, hRDp, rightPose.rotationDeg)
            val rotatedVisualGapDp = ((r.xPx / density) - overXR) - ((l.xPx / density) + wLDp + overXL)

            when (spec.kind) {
                FolioSleeveRowKind.OVERLAP -> {
                    glassOverlapCount++
                    consecutiveOverlaps++
                    if (consecutiveOverlaps > maxConsecutiveOverlaps) maxConsecutiveOverlaps = consecutiveOverlaps
                    assertTrue("overlap out of 4..8dp: ${spec.horizontalOverlapDp}", spec.horizontalOverlapDp in 3.9f..8.1f)
                    assertTrue("stagger on Glass overlap must be 20..28dp: ${spec.verticalStaggerDp}", spec.verticalStaggerDp in 19.9f..28.1f)
                    assertTrue("Right card must sit on top on overlapping rows", r.zIndex > l.zIndex)
                    assertTrue("Right card must sit lower on overlapping rows so left badge stays clear", r.yPx > l.yPx)
                }
                FolioSleeveRowKind.TIGHT_CLUSTER -> {
                    glassTightCount++
                    consecutiveOverlaps = 0
                    assertTrue("Glass tight rotated gap must be >= 7.5dp: $rotatedVisualGapDp", rotatedVisualGapDp >= 7.5f)
                    assertTrue("Glass tight stagger out of 8..18dp: ${spec.verticalStaggerDp}", spec.verticalStaggerDp in 7.9f..18.1f)
                }
                FolioSleeveRowKind.LOOSE -> {
                    glassLooseCount++
                    consecutiveOverlaps = 0
                    assertTrue("Glass loose rotated gap must be >= 11.5dp: $rotatedVisualGapDp", rotatedVisualGapDp >= 11.5f)
                    assertTrue("Glass loose stagger out of 5..16dp: ${spec.verticalStaggerDp}", spec.verticalStaggerDp in 4.9f..16.1f)
                }
                FolioSleeveRowKind.SINGLE -> error("Expected pair row")
            }
        }
        assertTrue("Glass Unbound overlap count should be ~30-35% (24..46 of 120), got $glassOverlapCount",
            glassOverlapCount in 24..46)
        assertTrue("Glass Unbound must never have 3 consecutive overlapping rows, got $maxConsecutiveOverlaps",
            maxConsecutiveOverlaps <= 2)
        assertTrue("Expected mix of TIGHT ($glassTightCount) and LOOSE ($glassLooseCount)",
            glassTightCount in 30..65 && glassLooseCount in 20..50)

        // Verify Folio Unbound preserves its 40% overlap frequency, 4..8dp cap, right-on-top lock & taller vertical rhythm
        var folioOverlapCount = 0
        var folioRowHeightSum = 0L
        for (i in 0 until rowCount) {
            val leftPath = "/storage/emulated/0/Movies/Row_${i}_A"
            val rightPath = "/storage/emulated/0/Movies/Row_${i}_B"
            val leftPose = computeFolioSleevePoses(leftPath, "b_${i}_a", FOLIO_UNBOUND_SALT).whole
            val rightPose = computeFolioSleevePoses(rightPath, "b_${i}_b", FOLIO_UNBOUND_SALT).whole
            val spec = computeFolioSleeveRowLayout(
                rowWidthDp = 360f,
                density = density,
                leftFolderKey = leftPath,
                leftBucketId = "b_${i}_a",
                leftPose = leftPose,
                rightFolderKey = rightPath,
                rightBucketId = "b_${i}_b",
                rightPose = rightPose,
                domainSalt = FOLIO_UNBOUND_SALT
            )
            assertTrue("minEdgeInsetDp < 6.dp: ${spec.minEdgeInsetDp}", spec.minEdgeInsetDp >= 6.0f)
            folioRowHeightSum += spec.rowHeightPx
            if (spec.kind == FolioSleeveRowKind.OVERLAP) {
                folioOverlapCount++
                assertTrue("Folio overlap out of 4..8dp: ${spec.horizontalOverlapDp}", spec.horizontalOverlapDp in 3.9f..8.1f)
                assertTrue("Folio stagger on overlap must be 20..30dp: ${spec.verticalStaggerDp}", spec.verticalStaggerDp in 19.9f..30.1f)
                assertTrue("Right card must sit on top on Folio overlapping rows", spec.items[1].zIndex > spec.items[0].zIndex)
                assertTrue("Right card must sit lower on Folio overlapping rows", spec.items[1].yPx > spec.items[0].yPx)
            }
        }
        assertTrue("Folio Unbound overlap count should remain ~40% (32..64 of 120), got $folioOverlapCount",
            folioOverlapCount in 32..64)
        assertTrue("Glass Unbound average row height should be tighter than Folio Unbound ($glassRowHeightSum vs $folioRowHeightSum)",
            glassRowHeightSum < folioRowHeightSum)

        // Odd last folder stays organically inside safe margins
        val singlePose = computeFolioSleevePoses("/storage/emulated/0/Movies/LastOdd", "odd1").whole
        val singleSpec = computeFolioSleeveRowLayout(
            rowWidthDp = 360f,
            density = density,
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
