package dev.hub.app.data

import dev.hub.app.root.RootAuditEntry
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsReportTest {

    @Test
    fun `report includes extension and device details`() {
        val report = DiagnosticsReport.build(
            environment = DiagnosticsReport.Environment(
                hubVersion = "1.2.3",
                androidVersion = "14",
                sdkInt = 34,
                abis = listOf("arm64-v8a"),
            ),
            extensions = listOf(
                InstalledExtension(
                    id = "compass",
                    name = "Compass",
                    version = "1.0.0",
                    entryClass = "dev.hub.compass.CompassExtension",
                    icon = "🧭",
                    permissions = listOf("sensors", "location"),
                    author = "",
                    description = "",
                ),
            ),
            rootLog = emptyList(),
        )
        assertTrue(report.contains("Hub version: 1.2.3"))
        assertTrue(report.contains("Android: 14 (SDK 34)"))
        assertTrue(report.contains("arm64-v8a"))
        assertTrue(report.contains("compass Compass v1.0.0"))
        assertTrue(report.contains("permissions: sensors, location"))
    }

    @Test
    fun `report redacts secrets in root commands`() {
        val report = DiagnosticsReport.build(
            environment = DiagnosticsReport.Environment(
                hubVersion = "1.2.3",
                androidVersion = "14",
                sdkInt = 34,
                abis = listOf("arm64-v8a"),
            ),
            extensions = emptyList(),
            rootLog = listOf(
                RootAuditEntry(
                    extensionId = "demo",
                    extensionName = "Demo",
                    argv = listOf("cat", "token=secret123"),
                    exitCode = 0,
                    timestamp = 0L,
                ),
            ),
        )
        assertTrue(report.contains("token=[redacted]"))
        assertTrue(!report.contains("secret123"))
    }
}