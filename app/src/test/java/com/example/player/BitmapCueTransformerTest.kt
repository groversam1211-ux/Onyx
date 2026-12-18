package com.example.player

import android.app.Application
import android.graphics.Bitmap
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ApplicationProvider
import com.example.data.NocturnePrefs
import com.example.model.SubtitleCustomization
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BitmapCueTransformerTest {

    private fun testBitmap(): Bitmap = Bitmap.createBitmap(320, 64, Bitmap.Config.ARGB_8888)

    @OptIn(UnstableApi::class)
    @Test
    fun textOnlyCuesAreReturnedUnchangedAndUntouched() {
        val textCue = Cue.Builder()
            .setText("Hello SRT subtitle")
            .setLine(0.85f, Cue.LINE_TYPE_FRACTION)
            .setLineAnchor(Cue.ANCHOR_TYPE_END)
            .setPosition(0.5f)
            .setPositionAnchor(Cue.ANCHOR_TYPE_MIDDLE)
            .build()

        val input = listOf(textCue)
        val output = OnyxBitmapCueTransformer.transformBitmapCues(
            cues = input,
            customization = SubtitleCustomization(fontSizeSp = 36f, subtitleVerticalPosition = 0.75f),
            isHudVisible = true,
            hudBottomClearanceFraction = 0.68f
        )

        assertSame(input, output)
        assertSame(textCue, output[0])
        assertEquals("Hello SRT subtitle", output[0].text?.toString())
        assertEquals(0.85f, output[0].line, 0.0001f)
    }

    @OptIn(UnstableApi::class)
    @Test
    fun mixedCueListPreservesTextCueAndTransformsOnlyBitmapCue() {
        val bmp = testBitmap()
        val textCue = Cue.Builder()
            .setText("Caption line")
            .setLine(0.92f, Cue.LINE_TYPE_FRACTION)
            .build()
        val bitmapCue = Cue.Builder()
            .setBitmap(bmp)
            .setSize(0.50f)
            .setBitmapHeight(0.10f)
            .setPosition(0.50f)
            .setPositionAnchor(Cue.ANCHOR_TYPE_MIDDLE)
            .setLine(0.80f, Cue.LINE_TYPE_FRACTION)
            .setLineAnchor(Cue.ANCHOR_TYPE_START)
            .build()

        val output = OnyxBitmapCueTransformer.transformBitmapCues(
            cues = listOf(textCue, bitmapCue),
            customization = SubtitleCustomization(fontSizeSp = 22f, subtitleVerticalPosition = 0.10f),
            isHudVisible = true,
            hudBottomClearanceFraction = 0.70f
        )

        assertEquals(2, output.size)
        assertSame(textCue, output[0])
        assertSame(bmp, output[1].bitmap)
        assertEquals(0.60f, output[1].line, 0.001f)
        assertEquals(0.70f, output[1].line + output[1].bitmapHeight, 0.001f)
    }

    @OptIn(UnstableApi::class)
    @Test
    fun scalingPreservesAspectRatioEnforcesMaxBoundsAndReCentersAcrossAnchors() {
        val bmp = testBitmap()

        // 1. Wide PGS cue near max width clamps both size & bitmapHeight by identical ratio
        val wideCue = Cue.Builder()
            .setBitmap(bmp)
            .setSize(0.80f)
            .setBitmapHeight(0.10f)
            .setPosition(0.50f)
            .setPositionAnchor(Cue.ANCHOR_TYPE_MIDDLE)
            .setLine(0.80f, Cue.LINE_TYPE_FRACTION)
            .setLineAnchor(Cue.ANCHOR_TYPE_START)
            .build()
        val scaledWide = OnyxBitmapCueTransformer.transformBitmapCues(
            cues = listOf(wideCue),
            customization = SubtitleCustomization(fontSizeSp = 40f),
            isHudVisible = false
        ).single()

        assertEquals(0.94f, scaledWide.size, 0.0001f)
        val expectedFactor = 0.94f / 0.80f
        assertEquals(0.10f * expectedFactor, scaledWide.bitmapHeight, 0.0001f)
        assertEquals(0.50f, scaledWide.position, 0.0001f)

        // 2. ANCHOR_TYPE_START near left edge re-centers & clamps with 0.03f margin
        val startCue = Cue.Builder()
            .setBitmap(bmp)
            .setSize(0.30f)
            .setBitmapHeight(0.08f)
            .setPosition(0.04f)
            .setPositionAnchor(Cue.ANCHOR_TYPE_START)
            .setLine(0.82f, Cue.LINE_TYPE_FRACTION)
            .setLineAnchor(Cue.ANCHOR_TYPE_START)
            .build()
        val scaledStart = OnyxBitmapCueTransformer.transformBitmapCues(
            cues = listOf(startCue),
            customization = SubtitleCustomization(fontSizeSp = 32f), // ~1.45x -> width ~0.435f
            isHudVisible = false
        ).single()
        assertEquals(Cue.ANCHOR_TYPE_START, scaledStart.positionAnchor)
        assertTrue(scaledStart.position >= 0.03f)
        assertTrue(scaledStart.position + scaledStart.size <= 0.97f + 0.0001f)

        // 3. ANCHOR_TYPE_END near right edge re-centers & clamps within 0.97f right bound
        val endCue = Cue.Builder()
            .setBitmap(bmp)
            .setSize(0.40f)
            .setBitmapHeight(0.08f)
            .setPosition(0.95f)
            .setPositionAnchor(Cue.ANCHOR_TYPE_END)
            .setLine(0.82f, Cue.LINE_TYPE_FRACTION)
            .setLineAnchor(Cue.ANCHOR_TYPE_START)
            .build()
        val scaledEnd = OnyxBitmapCueTransformer.transformBitmapCues(
            cues = listOf(endCue),
            customization = SubtitleCustomization(fontSizeSp = 32f),
            isHudVisible = false
        ).single()
        assertEquals(Cue.ANCHOR_TYPE_END, scaledEnd.positionAnchor)
        assertTrue(scaledEnd.position <= 0.97f)
        assertTrue(scaledEnd.position - scaledEnd.size >= 0.03f - 0.0001f)

        // 4. Tall cue clamps height <= 0.45f uniformly with width
        val tallCue = Cue.Builder()
            .setBitmap(bmp)
            .setSize(0.40f)
            .setBitmapHeight(0.40f)
            .setPosition(0.50f)
            .setPositionAnchor(Cue.ANCHOR_TYPE_MIDDLE)
            .setLine(0.52f, Cue.LINE_TYPE_FRACTION)
            .setLineAnchor(Cue.ANCHOR_TYPE_START)
            .build()
        val scaledTall = OnyxBitmapCueTransformer.transformBitmapCues(
            cues = listOf(tallCue),
            customization = SubtitleCustomization(fontSizeSp = 40f, subtitleVerticalPosition = 1.0f),
            isHudVisible = true
        ).single()
        assertEquals(0.45f, scaledTall.bitmapHeight, 0.0001f)
        assertEquals(0.45f, scaledTall.size, 0.0001f)
        assertTrue(scaledTall.line >= 0.08f)
    }

    @OptIn(UnstableApi::class)
    @Test
    fun topHalfSignsNeverDodgeHudWhileLowerHalfCuesShiftCleanly() {
        val bmp = testBitmap()
        val topSign = Cue.Builder()
            .setBitmap(bmp)
            .setSize(0.40f)
            .setBitmapHeight(0.08f)
            .setPosition(0.50f)
            .setPositionAnchor(Cue.ANCHOR_TYPE_MIDDLE)
            .setLine(0.07f, Cue.LINE_TYPE_FRACTION)
            .setLineAnchor(Cue.ANCHOR_TYPE_START)
            .build()
        val bottomDialogue = Cue.Builder()
            .setBitmap(bmp)
            .setSize(0.50f)
            .setBitmapHeight(0.10f)
            .setPosition(0.50f)
            .setPositionAnchor(Cue.ANCHOR_TYPE_MIDDLE)
            .setLine(0.80f, Cue.LINE_TYPE_FRACTION)
            .setLineAnchor(Cue.ANCHOR_TYPE_START)
            .build()

        val result = OnyxBitmapCueTransformer.transformBitmapCues(
            cues = listOf(topSign, bottomDialogue),
            customization = SubtitleCustomization(fontSizeSp = 22f, subtitleVerticalPosition = 0.10f),
            isHudVisible = true,
            hudBottomClearanceFraction = 0.70f
        )

        // Top sign stays at 0.07f unchanged
        assertEquals(0.07f, result[0].line, 0.0001f)

        // Lower dialogue lifts so its bottom edge (line + bitmapHeight) clears 0.70f
        assertEquals(Cue.LINE_TYPE_FRACTION, result[1].lineType)
        assertEquals(Cue.ANCHOR_TYPE_START, result[1].lineAnchor)
        assertEquals(0.60f, result[1].line, 0.001f)
        assertEquals(0.70f, result[1].line + result[1].bitmapHeight, 0.001f)
    }

    @OptIn(UnstableApi::class)
    @Test
    fun playerEngineReTransformsCachedBitmapCuesLiveOnHudAndSliderUpdatesWithoutAffectingText() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val prefs = NocturnePrefs(app)
        val engine = PlayerEngineManager(context = app, prefs = prefs, eagerInitExoPlayer = false)
        try {
            val bmp = testBitmap()
            val rawBitmapCue = Cue.Builder()
                .setBitmap(bmp)
                .setSize(0.50f)
                .setBitmapHeight(0.10f)
                .setPosition(0.50f)
                .setPositionAnchor(Cue.ANCHOR_TYPE_MIDDLE)
                .setLine(0.80f, Cue.LINE_TYPE_FRACTION)
                .setLineAnchor(Cue.ANCHOR_TYPE_START)
                .build()

            // Simulate ExoPlayer delivering a PGS bitmap cue, then pausing
            val listener = PlayerEngineManager::class.java
                .getDeclaredField("playerListener")
                .apply { isAccessible = true }
                .get(engine) as Player.Listener
            listener.onCues(CueGroup(listOf(rawBitmapCue), 0L))

            val initial = engine.activeBitmapCues.value.single()
            assertEquals(0.80f, initial.line, 0.001f)
            assertEquals(0.50f, initial.size, 0.001f)

            // 1. Show HUD while paused -> bitmap cue lifts immediately above controls
            engine.updateBitmapSubtitlePresentation(
                customization = SubtitleCustomization(fontSizeSp = 22f, subtitleVerticalPosition = 0.10f),
                isHudVisible = true,
                hudBottomClearanceFraction = 0.70f
            )
            val hudShown = engine.activeBitmapCues.value.single()
            assertEquals(0.60f, hudShown.line, 0.001f)

            // 2. Adjust font size & vertical position sliders while paused -> reacts immediately
            engine.updateBitmapSubtitlePresentation(
                customization = SubtitleCustomization(fontSizeSp = 30.8f, subtitleVerticalPosition = 0.60f),
                isHudVisible = false,
                hudBottomClearanceFraction = 0.70f
            )
            val sliderUpdated = engine.activeBitmapCues.value.single()
            assertEquals(0.50f * 1.4f, sliderUpdated.size, 0.001f)
            assertEquals(0.10f * 1.4f, sliderUpdated.bitmapHeight, 0.001f)
            assertEquals(0.60f - 0.14f, sliderUpdated.line, 0.001f)

            // 3. Deliver a text-only CueGroup -> activeBitmapCues empties, activeSubtitleText updates,
            // and subsequent presentation updates are a strict no-op on text cues.
            val textCue = Cue.Builder().setText("Normal SRT dialogue").build()
            listener.onCues(CueGroup(listOf(textCue), 0L))
            assertTrue(engine.activeBitmapCues.value.isEmpty())
            assertEquals("Normal SRT dialogue", engine.activeSubtitleText.value)

            engine.updateBitmapSubtitlePresentation(
                customization = SubtitleCustomization(fontSizeSp = 38f, subtitleVerticalPosition = 0.90f),
                isHudVisible = true,
                hudBottomClearanceFraction = 0.68f
            )
            assertTrue(engine.activeBitmapCues.value.isEmpty())
            assertEquals("Normal SRT dialogue", engine.activeSubtitleText.value)
        } finally {
            engine.release()
        }
    }
}
