package io.github.spike0en.artoptimizer

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class OptimizerCoreTest {
    private val target = requireNotNull(PackageId.parse("app.smarttube"))
    private val self = requireNotNull(PackageId.parse("io.github.spike0en.artoptimizer"))

    @Test fun builtInCommandsAreExactAndTyped() {
        assertEquals("pm list packages -3", SafeCommandRenderer.render(SafeAdbCommand.ListThirdPartyPackages))
        assertEquals("pm path app.smarttube", SafeCommandRenderer.render(SafeAdbCommand.PackagePath(target)))
        assertEquals("cmd package compile -m speed -f app.smarttube",
            SafeCommandRenderer.render(SafeAdbCommand.CompileSpeed(target)))
        assertEquals("cmd package compile -m speed-profile -f app.smarttube",
            SafeCommandRenderer.render(SafeAdbCommand.CompileSpeedProfile(target)))
        assertEquals("pm art dump app.smarttube", SafeCommandRenderer.render(SafeAdbCommand.ArtDump(target)))
        assertEquals("dumpsys package dexopt", SafeCommandRenderer.render(SafeAdbCommand.DexoptDump))
        assertTrue(SafeCommandRenderer.render(SafeAdbCommand.DeviceSnapshot).contains("__PROBE__=art-optimizer-ready"))
        assertEquals("pm grant io.github.spike0en.artoptimizer android.permission.WRITE_SECURE_SETTINGS",
            SafeCommandRenderer.render(SafeAdbCommand.GrantSecureSettings))
        assertNull(PackageId.parse("app.smarttube; id"))
    }

    @Test fun deviceSnapshotParsesValidAndFallbackIdentity() {
        val valid = """
            __PROBE__=art-optimizer-ready
            __ID__=abc123def
            __MFR__=SkyworthDigital
            __MDL__=UHD Google TV STB
            __REL__=14
            __SDK__=34
        """.trimIndent()
        val parsed = PackageOutputParser.parseDeviceSnapshot(valid)
        assertNotNull(parsed)
        assertEquals("SkyworthDigital", parsed!!.manufacturer)
        assertEquals("UHD Google TV STB", parsed.model)
        assertEquals("14", parsed.release)
        assertEquals("34", parsed.sdk)
        assertEquals("abc123def", parsed.stableId)
        assertTrue(parsed.strongIdentity)

        val nullId = valid.replace("abc123def", "null")
        val weak = PackageOutputParser.parseDeviceSnapshot(nullId)
        assertNotNull(weak)
        assertNull(weak!!.stableId)
        assertFalse(weak.strongIdentity)

        val badProbe = valid.replace("art-optimizer-ready", "wrong")
        assertNull(PackageOutputParser.parseDeviceSnapshot(badProbe))

        val missingModel = valid.lines().filterNot { it.startsWith("__MDL__=") }.joinToString("\n")
        assertNull(PackageOutputParser.parseDeviceSnapshot(missingModel))
    }

    @Test fun compilerFilterDefaultsAndSatisfactionMatchDeviceRoles() {
        assertEquals(CompilerFilter.SPEED, CompilerFilter.defaultForDevice(isTv = true))
        assertEquals(CompilerFilter.SPEED_PROFILE, CompilerFilter.defaultForDevice(isTv = false))
        assertTrue(CompilerFilter.SPEED.isSatisfiedBy("speed"))
        assertFalse(CompilerFilter.SPEED.isSatisfiedBy("speed-profile"))
        assertTrue(CompilerFilter.SPEED_PROFILE.isSatisfiedBy("speed"))
        assertTrue(CompilerFilter.SPEED_PROFILE.isSatisfiedBy("speed-profile"))
        assertFalse(CompilerFilter.SPEED_PROFILE.isSatisfiedBy("verify"))
        assertFalse(CompilerFilter.SPEED_PROFILE.isSatisfiedBy(null))
        assertEquals(CompilerFilter.SPEED_PROFILE, CompilerFilter.fromFlag("speed-profile"))
        assertNull(CompilerFilter.fromFlag("everything"))
    }

    @Test fun bulkCompilerFiltersParsesDexoptAndArtDumpOutput() {
        val dexopt = """
            Dexopt state:
              [android]
              [com.amazon.amazonvideo.livingroom]
                path: /data/app/base.apk
                  arm: [status=speed-profile] [reason=install-dm] [primary-abi]
              [app.smarttube]
                path: /data/app/smarttube/base.apk
                  arm64: [status=speed] [reason=cmdline]
                  arm: [status=speed] [reason=cmdline]
              [com.mixed.abi]
                path: /data/app/mixed/base.apk
                  arm64: [status=speed] [reason=cmdline]
                  secondary: [status=verify] [reason=vdex]
              [com.mixed.profile]
                path: /data/app/mixed2/base.apk
                  arm64: [status=speed-profile] [reason=bg-dexopt]
                  secondary: [status=verify] [reason=vdex]
              [com.mixed.speed.profile]
                path: /data/app/mixed3/base.apk
                  arm64: [status=speed] [reason=cmdline]
                  arm: [status=speed-profile] [reason=bg-dexopt]
              [com.empty.pkg]
              [com.android.bluetooth]
                path: /apex/Bluetooth.apk
                  arm: [status=verify] [reason=boot-after-ota]
        """.trimIndent()
        val filters = PackageOutputParser.bulkCompilerFilters(dexopt)
        assertEquals("speed-profile", filters[PackageId.parse("com.amazon.amazonvideo.livingroom")])
        assertEquals("speed", filters[PackageId.parse("app.smarttube")])
        assertEquals("verify", filters[PackageId.parse("com.mixed.abi")])
        assertEquals("verify", filters[PackageId.parse("com.mixed.profile")])
        assertEquals("speed-profile", filters[PackageId.parse("com.mixed.speed.profile")])
        assertNull(filters[PackageId.parse("com.empty.pkg")])
        assertNull(filters[PackageId.parse("android")])
        assertEquals("verify", filters[PackageId.parse("com.android.bluetooth")])
        assertEquals("verify", PackageOutputParser.compilerFilter("arm64: [status=speed-profile]\nsecondary: [status=verify]"))
        assertEquals("speed-profile", PackageOutputParser.compilerFilter("arm64: [status=speed]\narm: [status=speed-profile]"))
        assertTrue(PackageOutputParser.artReportsFilter("arm64: [status=speed-profile] [reason=cmdline]", CompilerFilter.SPEED_PROFILE))
        assertFalse(PackageOutputParser.artReportsFilter("arm64: [status=speed-profile]\nsecondary: [status=verify]", CompilerFilter.SPEED_PROFILE))
        assertTrue(PackageOutputParser.artReportsFilter("compiler-filter: speed-profile", CompilerFilter.SPEED_PROFILE))
    }

    @Test fun secondaryDexFilesAreIgnoredWhenReadingPrimaryFilter() {
        val dump = """
            [com.twitter.android]
              path: /data/app/twitter/base.apk
                arm64: [status=speed-profile] [reason=boot-after-mainline-update] [primary-abi]
              known secondary dex files:
                /data/user/0/com.twitter.android/app_pccache2/5/pcam.jar (removed)
                  arm64: [status=unknown] [reason=unknown] [primary-abi]
                /data/user/0/com.twitter.android/app_pccache2/5/live.jar
                  arm64: [status=verify] [reason=vdex] [primary-abi]
            [com.fully.compiled]
              path: /data/app/full/base.apk
                arm64: [status=speed] [reason=cmdline] [primary-abi]
              known secondary dex files:
                /data/user/0/com.fully.compiled/cache/dyn.jar
                  arm64: [status=verify] [reason=vdex]
            [com.uncompiled.base]
              path: /data/app/raw/base.apk
                arm64: [status=verify] [reason=install] [primary-abi]
        """.trimIndent()
        val filters = PackageOutputParser.bulkCompilerFilters(dump)
        assertEquals("speed-profile", filters[PackageId.parse("com.twitter.android")])
        assertEquals("speed", filters[PackageId.parse("com.fully.compiled")])
        assertEquals("verify", filters[PackageId.parse("com.uncompiled.base")])

        val twitterOnly = dump.substringBefore("[com.fully.compiled]")
        assertEquals("speed-profile", PackageOutputParser.compilerFilter(twitterOnly))
        assertTrue(PackageOutputParser.artReportsFilter(twitterOnly, CompilerFilter.SPEED_PROFILE))
        val fullOnly = dump.substringAfter("[com.fully.compiled]").substringBefore("[com.uncompiled.base]")
        assertTrue(PackageOutputParser.artReportsFilter(fullOnly, CompilerFilter.SPEED))
    }

    @Test fun packageOutputToleratesOemNoise() {
        assertEquals(listOf("app.smarttube", "com.example.other"),
            PackageOutputParser.thirdPartyPackages("notice\npackage:app.smarttube\npackage:bad space\npackage:com.example.other\n")
                .map { it.value })
        assertEquals(42L to "1.2.3", PackageOutputParser.version("random\n versionCode=42 minSdk=30\n versionName=1.2.3\n"))
        assertEquals(null to null, PackageOutputParser.version("unknown OEM output"))
        assertTrue(PackageOutputParser.artReportsSpeed("status=speed"))
        assertTrue(PackageOutputParser.artReportsSpeed("arm64: [status=speed] [reason=cmdline]"))
        assertFalse(PackageOutputParser.artReportsSpeed("arm64: [status=speed-profile]"))
        assertFalse(PackageOutputParser.artReportsSpeed("arm64: [status=speed]\nsecondary: [status=verify]"))
        assertFalse(PackageOutputParser.artReportsSpeed("help: use speed to compile"))
        assertEquals("speed", PackageOutputParser.compilerFilter("arm64: [status=speed] [reason=cmdline]"))
        assertEquals("speed-profile", PackageOutputParser.compilerFilter("arm64: [status=speed-profile] [reason=bg-dexopt]"))
        assertEquals("verify", PackageOutputParser.compilerFilter("arm64: [status=verify] [reason=vdex]"))
    }

    @Test fun compileCapabilityAcceptsHelpUsageDespiteNonzeroHelpExit() {
        val tvHelp = ShellResult("Package manager (package) commands:\n  compile [-m COMPILER_FILTER] [-f] PACKAGE\n", "", 255)
        assertTrue(CapabilityProbe.supportsCompile(tvHelp))
        assertFalse(CapabilityProbe.supportsCompile(ShellResult("Error: unknown compile command", "", 255)))
        assertFalse(CapabilityProbe.supportsCompile(ShellResult("", "", 0)))
        assertFalse(CapabilityProbe.supportsCompile(null))
    }

    @Test fun versionChangeRequiresSuccessfulRecord() {
        val record = OptimizationRecord(target, 4L, "speed", 1L, "Success", ValidationLevel.COMMAND)
        assertFalse(updatedSinceOptimization(4L, record))
        assertTrue(updatedSinceOptimization(5L, record))
        assertFalse(updatedSinceOptimization(null, record))
        assertTrue(updatedSinceOptimization(5L, record.copy(result = "Failed")))
        val failure = terminalRecord(record, OptimizationEvent(target, OptimizationPhase.FAILED, 1, 1,
            "compile failed", atMillis = 10L))!!
        assertEquals(4L, failure.optimizedVersionCode)
        assertEquals(1L, failure.lastSuccessfulAtMillis)
        assertEquals(10L, failure.timestampMillis)
    }

    @Test fun successfulBatchReportsRealTerminalCountAndArtValidation() = runBlocking {
        val other = requireNotNull(PackageId.parse("com.example.other"))
        val shell = FakeShell(artOutput = "compiler-filter: speed")
        val events = ArtOptimizer(shell) { 123L }.optimize(listOf(target, other), self).toList()
        assertEquals(listOf(1, 2), events.filter { it.phase == OptimizationPhase.COMPLETED }.map { it.completed })
        assertEquals(ValidationLevel.ART_STATE, events.first { it.phase == OptimizationPhase.COMPLETED }.record?.validationLevel)
        assertTrue(events.any { it.phase == OptimizationPhase.COMPILING && it.message.isEmpty() })
        assertEquals(2, events.last().total)
        assertEquals(123L, events.last().record?.timestampMillis)
    }

    @Test fun unavailableArtStateDoesNotBecomeVerified() = runBlocking {
        val shell = FakeShell(artOutput = "unsupported")
        val events = ArtOptimizer(shell).optimize(listOf(target), self).toList()
        assertEquals(ValidationLevel.COMMAND, events.last().record?.validationLevel)
        assertEquals("Command validated", events.last().message)
    }

    @Test fun artDumpCanValidateSpeedEvenWhenOemArtHelpIsUnsupported() = runBlocking {
        val shell = object : SafeShell {
            override suspend fun shell(command: SafeAdbCommand): ShellResult = when (command) {
                SafeAdbCommand.ArtHelp -> ShellResult("", "Unknown 'art' sub-command 'help'", 1)
                is SafeAdbCommand.ArtDump -> ShellResult(
                    "[$target]\n  arm: [status=speed] [reason=cmdline] [primary-abi]", "", 0,
                )
                else -> FakeShell().shell(command)
            }
        }
        assertFalse(shell.shell(SafeAdbCommand.ArtHelp).succeeded)
        assertTrue(shell.shell(SafeAdbCommand.ArtDump(self)).succeeded)
        val events = ArtOptimizer(shell).optimize(listOf(target), self).toList()
        assertEquals(ValidationLevel.ART_STATE, events.last().record?.validationLevel)
    }

    @Test fun missingAndCompileFailureAreTerminalWithoutFalseSuccess() = runBlocking {
        val missing = ArtOptimizer(FakeShell(missing = true)).optimize(listOf(target), self).toList()
        assertEquals(OptimizationPhase.SKIPPED, missing.last().phase)
        assertEquals(1, missing.last().completed)
        val failed = ArtOptimizer(FakeShell(compileFails = true)).optimize(listOf(target), self).toList()
        assertEquals(OptimizationPhase.FAILED, failed.last().phase)
        assertNull(failed.last().record)
    }

    @Test fun optimizerNeverCompilesItself() = runBlocking {
        val shell = FakeShell()
        val events = ArtOptimizer(shell).optimize(listOf(self), self).toList()
        assertEquals(OptimizationPhase.SKIPPED, events.last().phase)
        assertTrue(shell.commands.isEmpty())
    }

    @Test fun lostConnectionStopsBatchAndNeverReplaysAnInterruptedCompile() = runBlocking {
        val other = requireNotNull(PackageId.parse("com.example.other"))
        val commands = mutableListOf<SafeAdbCommand>()
        val shell = object : SafeShell {
            override suspend fun shell(command: SafeAdbCommand): ShellResult {
                commands += command
                if (command is SafeAdbCommand.CompileSpeed) throw AdbConnectionException("TLS failure")
                return FakeShell().shell(command)
            }
        }
        val events = ArtOptimizer(shell).optimize(listOf(target, other), self).toList()
        assertEquals(OptimizationPhase.FAILED, events.last().phase)
        assertTrue(events.last().connectionLost)
        assertTrue(events.last().message.contains("result unknown"))
        assertEquals(1, events.last().completed)
        assertEquals(2, events.last().total)
        assertEquals(1, commands.count { it is SafeAdbCommand.CompileSpeed })
        assertFalse(events.any { it.packageId == other })
        assertNull(events.last().record)
    }

    @Test fun consolePrefixOnlyChangesExplicitConsoleInput() {
        assertEquals("pm list packages -3", ConsoleCommand.normalize("adb shell pm list packages -3"))
        assertEquals("pm list packages -3", ConsoleCommand.normalize("pm list packages -3"))
        assertEquals("adb push x y", ConsoleCommand.normalize("adb push x y"))
    }

    @Test fun consoleHistoryIsBoundedAndDeduplicated() {
        val commands = (1..40).fold(emptyList<String>()) { previous, number ->
            ConsoleHistory.add(previous, "echo $number")
        }
        assertEquals(20, commands.size)
        assertEquals("echo 40", commands.first())
        assertEquals("echo 21", commands.last())
        assertEquals(20, ConsoleHistory.add(commands, "echo 25").size)
        assertEquals("echo 25", ConsoleHistory.add(commands, "echo 25").first())
        assertEquals(500, ConsoleHistory.add(emptyList(), "x".repeat(1000)).first().length)
    }

    @Test fun deviceIdentityPrefersStableIdentifierAndFallsBackWithLowerConfidence() {
        val a = DeviceProfile("Acme", "TV", "13", "33", "device-A")
        val b = a.copy(stableId = "device-B")
        assertFalse(a.matches(b))
        assertTrue(a.matches(a.copy()))
        assertTrue(a.copy(stableId = null).matches(b.copy(stableId = null)))
        assertFalse(a.copy(stableId = null).matches(b.copy(stableId = null, model = "Phone")))
    }

    @Test fun needsOptimizationFollowsBatchEligibilityRules() {
        val installed = InstalledPackage(target, 10L, "1.0")
        assertTrue(needsOptimization(installed, null))
        val liveSpeed = InstalledPackage(target, 10L, "1.0", "speed")
        assertFalse(needsOptimization(liveSpeed, null))
        val liveVerify = InstalledPackage(target, 10L, "1.0", "verify")
        assertTrue(needsOptimization(liveVerify, null))
        val successSameVersion = OptimizationRecord(target, 10L, "speed", 100L, "Success", ValidationLevel.COMMAND)
        assertFalse(needsOptimization(installed, successSameVersion))
        val updatedApp = InstalledPackage(target, 11L, "1.1")
        assertTrue(needsOptimization(updatedApp, successSameVersion))
        val failedRecord = OptimizationRecord(target, 10L, "speed", 100L, "Compilation failed", ValidationLevel.COMMAND)
        assertFalse(needsOptimization(installed, failedRecord))
        val skippedRecord = OptimizationRecord(target, null, "speed", 100L, "Package is not installed", ValidationLevel.COMMAND)
        assertFalse(needsOptimization(installed, skippedRecord))
    }

    @Test fun pendingPackagesFiltersConfiguredInstalledNeedingOptimization() {
        val other = requireNotNull(PackageId.parse("app.other"))
        val notInstalled = requireNotNull(PackageId.parse("app.missing"))
        val configured = listOf(target, other, notInstalled)
        val installed = listOf(target, other)
        val versions = mapOf(
            target to InstalledPackage(target, 10L, "1.0"),
            other to InstalledPackage(other, 20L, "2.0"),
        )
        val records = mapOf(
            target to OptimizationRecord(target, 10L, "speed", 100L, "Success", ValidationLevel.COMMAND),
        )
        assertEquals(listOf(other), pendingPackages(configured, installed, versions, records))
        val recordsAllDone = records + (other to OptimizationRecord(other, 20L, "speed", 100L, "Success", ValidationLevel.ART_STATE))
        assertEquals(emptyList<PackageId>(), pendingPackages(configured, installed, versions, recordsAllDone))
    }

    @Test fun speedProfileModeValidatesAndPersistsFilter() = runBlocking {
        val shell = FakeShell(artOutput = "arm64: [status=speed-profile] [reason=cmdline]")
        val events = ArtOptimizer(shell) { 456L }.optimize(listOf(target), self, CompilerFilter.SPEED_PROFILE).toList()
        assertTrue(shell.commands.any { it is SafeAdbCommand.CompileSpeedProfile })
        assertFalse(shell.commands.any { it is SafeAdbCommand.CompileSpeed })
        val record = events.last().record!!
        assertEquals("speed-profile", record.filter)
        assertEquals(ValidationLevel.ART_STATE, record.validationLevel)
        assertEquals(456L, record.timestampMillis)
    }

    @Test fun speedProfilePendingLogicRespectsLiveAndRecordedFilters() {
        val speedApp = requireNotNull(PackageId.parse("app.speed"))
        val profileApp = requireNotNull(PackageId.parse("app.profile"))
        val verifyApp = requireNotNull(PackageId.parse("app.verify"))
        val configured = listOf(speedApp, profileApp, verifyApp)
        val versions = mapOf(
            speedApp to InstalledPackage(speedApp, 1L, "1.0", "speed"),
            profileApp to InstalledPackage(profileApp, 1L, "1.0", "speed-profile"),
            verifyApp to InstalledPackage(verifyApp, 1L, "1.0", "verify"),
        )
        assertEquals(
            listOf(verifyApp),
            pendingPackages(configured, configured, versions, emptyMap(), CompilerFilter.SPEED_PROFILE),
        )
        assertEquals(
            listOf(profileApp, verifyApp),
            pendingPackages(configured, configured, versions, emptyMap(), CompilerFilter.SPEED),
        )
        val profileSuccess = OptimizationRecord(target, 10L, "speed-profile", 100L, "Success", ValidationLevel.ART_STATE)
        assertFalse(needsOptimization(InstalledPackage(target, 10L, "1.0"), profileSuccess, CompilerFilter.SPEED_PROFILE))
        assertTrue(needsOptimization(InstalledPackage(target, 10L, "1.0"), profileSuccess, CompilerFilter.SPEED))
        val speedSuccess = OptimizationRecord(target, 10L, "speed", 100L, "Success", ValidationLevel.ART_STATE)
        assertFalse(needsOptimization(InstalledPackage(target, 10L, "1.0"), speedSuccess, CompilerFilter.SPEED_PROFILE))
        assertTrue(needsOptimization(InstalledPackage(target, 10L, "1.0", "verify"), speedSuccess, CompilerFilter.SPEED_PROFILE))

        val profileNoProfileYet = OptimizationRecord(target, 10L, "speed-profile", 100L, "Success", ValidationLevel.COMMAND)
        assertFalse(needsOptimization(InstalledPackage(target, 10L, "1.0", "verify"), profileNoProfileYet, CompilerFilter.SPEED_PROFILE))
        assertTrue(needsOptimization(InstalledPackage(target, 11L, "1.1", "verify"), profileNoProfileYet, CompilerFilter.SPEED_PROFILE))
        assertTrue(needsOptimization(InstalledPackage(target, 10L, "1.0", "verify"), profileNoProfileYet, CompilerFilter.SPEED))

        val profilePreviouslyVerified = OptimizationRecord(target, 10L, "speed-profile", 100L, "Success", ValidationLevel.ART_STATE)
        assertTrue(needsOptimization(InstalledPackage(target, 10L, "1.0", "verify"), profilePreviouslyVerified, CompilerFilter.SPEED_PROFILE))
    }

    @Test fun speedProfileWithoutUsageProfileReportsVerifyFeedback() = runBlocking {
        val shell = FakeShell(artOutput = "arm64: [status=verify] [reason=vdex]")
        val events = ArtOptimizer(shell).optimize(listOf(target), self, CompilerFilter.SPEED_PROFILE).toList()
        val done = events.last()
        assertEquals(OptimizationPhase.COMPLETED, done.phase)
        assertEquals(ValidationLevel.COMMAND, done.record?.validationLevel)
        assertEquals("No usage profile yet (verify)", done.message)
    }

    @Test fun pendingPackagesIncludesSystemPackagesWhenConfigured() {
        val systemApp = requireNotNull(PackageId.parse("com.android.vending"))
        val configured = listOf(systemApp)
        val allInstalled = setOf(systemApp)
        val versions = mapOf(systemApp to InstalledPackage(systemApp, 8000L, "35.0", compilerFilter = "speed-profile"))
        val records = emptyMap<PackageId, OptimizationRecord>()
        assertEquals(listOf(systemApp), pendingPackages(configured, allInstalled, versions, records))
    }

    private class FakeShell(
        private val missing: Boolean = false,
        private val compileFails: Boolean = false,
        private val artOutput: String = "unsupported",
    ) : SafeShell {
        val commands = mutableListOf<SafeAdbCommand>()
        override suspend fun shell(command: SafeAdbCommand): ShellResult {
            commands += command
            return when (command) {
                is SafeAdbCommand.PackagePath -> if (missing) ShellResult("", "not found", 1)
                    else ShellResult("package:/data/app/base.apk", "", 0)
                is SafeAdbCommand.PackageDump -> ShellResult("versionCode=3 versionName=1.0", "", 0)
                is SafeAdbCommand.CompileSpeed,
                is SafeAdbCommand.CompileSpeedProfile -> if (compileFails) ShellResult("Failure", "", 1)
                    else ShellResult("Success", "", 0)
                is SafeAdbCommand.ArtDump -> ShellResult(artOutput, "", if (artOutput == "unsupported") 1 else 0)
                else -> ShellResult("", "", 0)
            }
        }
    }
}
