package com.pikaa.ai

import android.content.Context
import android.provider.Settings
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.test.core.app.ApplicationProvider
import com.pikaa.ai.data.preferences.UserPreferencesRepository
import com.pikaa.ai.data.security.EncryptedSecretStore
import com.pikaa.ai.ui.components.AccessibilityConfig
import com.pikaa.ai.ui.components.ChartBlockData
import com.pikaa.ai.ui.components.ChartDataPoint
import com.pikaa.ai.ui.components.ChartKind
import com.pikaa.ai.ui.components.buildAccessibleChartSummary
import com.pikaa.ai.ui.components.isSystemReducedMotionEnabled
import com.pikaa.ai.ui.theme.HighContrastDarkGlassPalette
import com.pikaa.ai.ui.theme.HighContrastLightGlassPalette
import com.pikaa.ai.ui.theme.PikaaBackgroundDark
import com.pikaa.ai.ui.theme.PikaaBackgroundLight
import com.pikaa.ai.ui.theme.PikaaTextSecondaryDark
import com.pikaa.ai.ui.theme.PikaaTextSecondaryLight
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.max
import kotlin.math.min

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccessibilityUpgradeTest {

    private lateinit var context: Context
    private lateinit var prefsRepo: UserPreferencesRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val secretStore = EncryptedSecretStore(context)
        prefsRepo = UserPreferencesRepository(context, secretStore)
    }

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = foreground.luminance().toDouble()
        val l2 = background.luminance().toDouble()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    @Test
    fun accessibilityPreferencesPersistAndClampTextScale() = runBlocking {
        prefsRepo.setTextScaleFactor(1.30f)
        prefsRepo.setHighContrastEnabled(true)
        prefsRepo.setReducedMotionEnabled(true)

        val updated = prefsRepo.preferencesFlow.first()
        assertEquals(1.30f, updated.textScaleFactor, 0.001f)
        assertTrue(updated.highContrastEnabled)
        assertTrue(updated.reducedMotionEnabled)

        // Clamping above max and below min
        prefsRepo.setTextScaleFactor(2.8f)
        assertEquals(
            AccessibilityConfig.MAX_TEXT_SCALE,
            prefsRepo.preferencesFlow.first().textScaleFactor,
            0.001f
        )

        prefsRepo.setTextScaleFactor(0.25f)
        assertEquals(
            AccessibilityConfig.MIN_TEXT_SCALE,
            prefsRepo.preferencesFlow.first().textScaleFactor,
            0.001f
        )

        // Reset back to defaults
        prefsRepo.setTextScaleFactor(1.0f)
        prefsRepo.setHighContrastEnabled(false)
        prefsRepo.setReducedMotionEnabled(false)
        val reset = prefsRepo.preferencesFlow.first()
        assertEquals(1.0f, reset.textScaleFactor, 0.001f)
        assertFalse(reset.highContrastEnabled)
        assertFalse(reset.reducedMotionEnabled)
    }

    @Test
    fun accessibilityConfigResolvesEffectiveReducedMotionFromUserAndSystem() {
        assertFalse(
            AccessibilityConfig(userReducedMotion = false, systemReducedMotion = false)
                .effectiveReducedMotion
        )
        assertTrue(
            AccessibilityConfig(userReducedMotion = true, systemReducedMotion = false)
                .effectiveReducedMotion
        )
        assertTrue(
            AccessibilityConfig(userReducedMotion = false, systemReducedMotion = true)
                .effectiveReducedMotion
        )
        assertTrue(
            AccessibilityConfig(userReducedMotion = true, systemReducedMotion = true)
                .effectiveReducedMotion
        )
    }

    @Test
    fun systemReducedMotionReadsAndroidAnimatorDurationScale() {
        Settings.Global.putFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            0f
        )
        assertTrue(isSystemReducedMotionEnabled(context))

        Settings.Global.putFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1.0f
        )
        assertFalse(isSystemReducedMotionEnabled(context))
    }

    @Test
    fun chartSummaryProducesDetailedScreenReaderDescriptionsForAllKinds() {
        val barChart = ChartBlockData(
            kind = ChartKind.BAR,
            title = "Quarterly Revenue",
            unit = "M",
            points = listOf(
                ChartDataPoint("Q1", 12f),
                ChartDataPoint("Q2", 18.5f),
                ChartDataPoint("Q3", 9f)
            )
        )
        val barSummary = buildAccessibleChartSummary(barChart)
        assertTrue(barSummary.contains("bar chart", ignoreCase = true))
        assertTrue(barSummary.contains("Quarterly Revenue"))
        assertTrue(barSummary.contains("3 data points"))
        assertTrue(barSummary.contains("Q2"))
        assertTrue(barSummary.contains("Q3"))

        val lineChart = ChartBlockData(
            kind = ChartKind.LINE,
            title = "Daily Active Users",
            unit = null,
            points = listOf(
                ChartDataPoint("Mon", 100f),
                ChartDataPoint("Tue", 250f)
            )
        )
        val lineSummary = buildAccessibleChartSummary(lineChart)
        assertTrue(lineSummary.contains("line chart", ignoreCase = true))
        assertTrue(lineSummary.contains("Daily Active Users"))
        assertTrue(lineSummary.contains("Tue"))

        val pieChart = ChartBlockData(
            kind = ChartKind.PIE,
            title = "Budget Breakdown",
            unit = "%",
            points = listOf(
                ChartDataPoint("R&D", 60f),
                ChartDataPoint("Ops", 40f)
            )
        )
        val pieSummary = buildAccessibleChartSummary(pieChart)
        assertTrue(pieSummary.contains("pie chart", ignoreCase = true))
        assertTrue(pieSummary.contains("Budget Breakdown"))
        assertTrue(pieSummary.contains("60%"))
        assertTrue(pieSummary.contains("40%"))
    }

    @Test
    fun colorPalettesMeetWcagContrastThresholds() {
        // Baseline secondary text on dark/light backgrounds must meet WCAG AA (>= 4.5:1)
        val darkBaselineRatio = contrastRatio(PikaaTextSecondaryDark, PikaaBackgroundDark)
        assertTrue("Expected dark secondary contrast >= 4.5, was $darkBaselineRatio", darkBaselineRatio >= 4.5)

        val lightBaselineRatio = contrastRatio(PikaaTextSecondaryLight, PikaaBackgroundLight)
        assertTrue("Expected light secondary contrast >= 4.5, was $lightBaselineRatio", lightBaselineRatio >= 4.5)

        // High-contrast subtle text & cyan accent must achieve WCAG AAA (>= 7.0:1) on their backgrounds
        val hcDarkSubtleRatio = contrastRatio(HighContrastDarkGlassPalette.subtleText, HighContrastDarkGlassPalette.backgroundBase)
        assertTrue("Expected HC dark subtle contrast >= 7.0, was $hcDarkSubtleRatio", hcDarkSubtleRatio >= 7.0)

        val hcDarkCyanRatio = contrastRatio(HighContrastDarkGlassPalette.accentCyan, HighContrastDarkGlassPalette.backgroundBase)
        assertTrue("Expected HC dark accent contrast >= 7.0, was $hcDarkCyanRatio", hcDarkCyanRatio >= 7.0)

        val hcLightSubtleRatio = contrastRatio(HighContrastLightGlassPalette.subtleText, HighContrastLightGlassPalette.backgroundBase)
        assertTrue("Expected HC light subtle contrast >= 7.0, was $hcLightSubtleRatio", hcLightSubtleRatio >= 7.0)
    }
}
