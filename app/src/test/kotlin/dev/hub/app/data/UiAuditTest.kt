package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UiAuditTest {

    private fun input(
        widthDp: Int = 411,
        fontScale: Float = 1f,
        colors: List<UiColorPair> = listOf(UiColorPair("text on background", 0xFF000000, 0xFFFFFFFF)),
        effectsEnabled: Boolean = false,
        effectLayers: Int = 0,
        effectDensity: Float = 0f,
        appLock: AppLockScope = AppLockScope.OFF,
        appLockTimeout: LockTimeout = LockTimeout.ONE_MINUTE,
        screenReaderOn: Boolean = false,
        touchTargetDp: Int = 48,
        smallestTextSp: Float = 12f,
    ) = UiAuditInput(
        widthDp = widthDp,
        heightDp = 891,
        fontScale = fontScale,
        density = 2.625f,
        landscape = false,
        sdkInt = 33,
        themeName = "Aurora",
        isThemePack = false,
        colors = colors,
        effectsEnabled = effectsEnabled,
        effectLayers = effectLayers,
        effectDensity = effectDensity,
        reducedMotion = false,
        batterySaver = false,
        appLock = appLock,
        appLockTimeout = appLockTimeout,
        advancedMode = false,
        installed = 3,
        disabled = 0,
        updatesWaiting = 1,
        screenReaderOn = screenReaderOn,
        touchTargetDp = touchTargetDp,
        smallestTextSp = smallestTextSp,
    )

    @Test
    fun `black text on white passes the text contrast check`() {
        assertEquals(21.0, UiAudit.contrastRatio(0xFF000000, 0xFFFFFFFF), 0.01)
        assertEquals(1.0, UiAudit.contrastRatio(0xFF777777, 0xFF777777), 0.01)
    }

    @Test
    fun `a normal phone passes the screen and font checks`() {
        val checks = UiAudit.checks(input())
        assertEquals(UiCheckStatus.PASS, checks.first { it.title == "Screen width" }.status)
        assertEquals(UiCheckStatus.PASS, checks.first { it.title == "Font size" }.status)
    }

    @Test
    fun `a small screen and a large font warn the owner`() {
        val checks = UiAudit.checks(input(widthDp = 320, fontScale = 1.8f))
        assertEquals(UiCheckStatus.WARN, checks.first { it.title == "Screen width" }.status)
        assertEquals(UiCheckStatus.WARN, checks.first { it.title == "Font size" }.status)
    }

    @Test
    fun `a low contrast text pair fails and a mid pair warns`() {
        val checks = UiAudit.checks(
            input(
                colors = listOf(
                    UiColorPair("text on background", 0xFF555555, 0xFF444444),
                    UiColorPair("text on surface", 0xFFAAAAAA, 0xFF555555),
                ),
            ),
        )
        assertEquals(UiCheckStatus.FAIL, checks.first { it.title == "Readability: text on background" }.status)
        assertEquals(UiCheckStatus.WARN, checks.first { it.title == "Readability: text on surface" }.status)
    }

    @Test
    fun `accessibility checks pass on a normal look and warn on small targets or tiny text`() {
        val ok = UiAudit.checks(input())
        assertEquals(UiCheckStatus.PASS, ok.first { it.title == "Touch targets" }.status)
        assertEquals(UiCheckStatus.PASS, ok.first { it.title == "Text size" }.status)
        assertEquals(UiCheckStatus.PASS, ok.first { it.title == "Screen reader" }.status)
        assertEquals(UiCheckStatus.PASS, ok.first { it.title == "Labels and state" }.status)

        val bad = UiAudit.checks(input(touchTargetDp = 36, smallestTextSp = 9f))
        assertEquals(UiCheckStatus.WARN, bad.first { it.title == "Touch targets" }.status)
        assertEquals(UiCheckStatus.WARN, bad.first { it.title == "Text size" }.status)
    }

    @Test
    fun `screen reader state appears in the report`() {
        val on = UiAudit.report(input(screenReaderOn = true), "1.6.0")
        assertTrue(on.contains("TalkBack is on"))
        assertTrue(on.contains("Screen reader: on"))
        val off = UiAudit.report(input(screenReaderOn = false), "1.6.0")
        assertTrue(off.contains("TalkBack is off"))
        assertFalse(off.contains("Screen reader: on"))
    }

    @Test
    fun `three heavy effect layers warn about smoothness`() {
        val checks = UiAudit.checks(input(effectsEnabled = true, effectLayers = 3, effectDensity = 1.8f))
        assertEquals(UiCheckStatus.WARN, checks.first { it.title == "Background effects" }.status)
    }

    @Test
    fun `a timeout of never warns while a timeout passes`() {
        val never = UiAudit.checks(
            input(appLock = AppLockScope.APP, appLockTimeout = LockTimeout.NEVER),
        ).first { it.title == "App lock" }
        assertEquals(UiCheckStatus.WARN, never.status)
        val minute = UiAudit.checks(
            input(appLock = AppLockScope.APP, appLockTimeout = LockTimeout.ONE_MINUTE),
        ).first { it.title == "App lock" }
        assertEquals(UiCheckStatus.PASS, minute.status)
    }

    @Test
    fun `the report includes the environment every check and no secret`() {
        val subject = input(widthDp = 320)
        val report = UiAudit.report(subject, "1.6.0")
        assertTrue(report.contains("Hub version: 1.6.0"))
        assertTrue(report.contains("320 x 891 dp"))
        assertTrue(report.contains("Aurora (built-in palette)"))
        assertTrue(report.contains("[WARN] Screen width"))
        assertTrue(report.contains("Phone check:"))
        assertFalse(report.contains("ghp_"))
    }

    @Test
    fun `summary counts failures warnings and passes`() {
        val pass = UiCheck("a", UiCheckStatus.PASS, "")
        val warn = UiCheck("b", UiCheckStatus.WARN, "")
        val fail = UiCheck("c", UiCheckStatus.FAIL, "")
        assertEquals("All checks passed", UiAudit.summary(listOf(pass)))
        assertEquals("1 warning(s), no hard problems", UiAudit.summary(listOf(pass, warn)))
        assertEquals("1 problem(s), 1 warning(s)", UiAudit.summary(listOf(fail, warn, pass)))
    }
}
