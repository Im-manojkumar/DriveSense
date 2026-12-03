package com.drivesense.ai.ai

import com.drivesense.ai.domain.model.DetectionQuality
import org.junit.Assert.assertEquals
import org.junit.Test

class DetectionQualityAnalyzerTest {

    @Test
    fun normalLightAndFaceSizeIsGood() {
        assertEquals(DetectionQuality.GOOD, DetectionQualityAnalyzer.classify(120f, 0.45f))
    }

    @Test
    fun darkOrBacklitFaceIsLowLight() {
        assertEquals(DetectionQuality.LOW_LIGHT, DetectionQualityAnalyzer.classify(30f, 0.45f))
        assertEquals(DetectionQuality.LOW_LIGHT, DetectionQualityAnalyzer.classify(30f, null))
    }

    @Test
    fun veryBrightImageIsTooBright() {
        assertEquals(DetectionQuality.TOO_BRIGHT, DetectionQualityAnalyzer.classify(240f, 0.45f))
    }

    @Test
    fun smallFaceIsFlaggedOnlyWhenLightIsFine() {
        assertEquals(DetectionQuality.FACE_TOO_SMALL, DetectionQualityAnalyzer.classify(120f, 0.1f))
        assertEquals(DetectionQuality.LOW_LIGHT, DetectionQualityAnalyzer.classify(30f, 0.1f))
    }

    @Test
    fun unknownBrightnessIsNotTreatedAsDark() {
        assertEquals(DetectionQuality.GOOD, DetectionQualityAnalyzer.classify(-1f, 0.45f))
        assertEquals(DetectionQuality.GOOD, DetectionQualityAnalyzer.classify(-1f, null))
    }
}
