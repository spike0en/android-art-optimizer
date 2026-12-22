package io.github.spike0en.artoptimizer

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.CancellationException

enum class CompilerFilter(val flag: String) {
    SPEED("speed"),
    SPEED_PROFILE("speed-profile");

    fun isSatisfiedBy(liveFilter: String?): Boolean = when (this) {
        SPEED -> liveFilter == SPEED.flag
        SPEED_PROFILE -> liveFilter == SPEED_PROFILE.flag || liveFilter == SPEED.flag
    }

    companion object {
        fun fromFlag(raw: String?): CompilerFilter? = entries.firstOrNull { it.flag == raw }
        fun defaultForDevice(isTv: Boolean): CompilerFilter = if (isTv) SPEED else SPEED_PROFILE
    }
}

/** Only these commands can be produced by the built-in workflow. */
sealed interface SafeAdbCommand {
    data object ListThirdPartyPackages : SafeAdbCommand
    data object Probe : SafeAdbCommand
    data object DeviceId : SafeAdbCommand
    data object Manufacturer : SafeAdbCommand
    data object Model : SafeAdbCommand
    data object AndroidRelease : SafeAdbCommand
    data object Sdk : SafeAdbCommand
    data object ShellUid : SafeAdbCommand
    data object CompileHelp : SafeAdbCommand
    data object ArtHelp : SafeAdbCommand
    data class PackagePath(val packageId: PackageId) : SafeAdbCommand
    data class PackageDump(val packageId: PackageId) : SafeAdbCommand
    data class ForceStop(val packageId: PackageId) : SafeAdbCommand
    data class CompileSpeed(val packageId: PackageId) : SafeAdbCommand
    data class CompileSpeedProfile(val packageId: PackageId) : SafeAdbCommand
    data class ArtDump(val packageId: PackageId) : SafeAdbCommand
    data object DeviceSnapshot : SafeAdbCommand
    data object DexoptDump : SafeAdbCommand
    data object GrantSecureSettings : SafeAdbCommand
}

object SafeCommandRenderer {
    fun render(command: SafeAdbCommand): String = when (command) {
        SafeAdbCommand.ListThirdPartyPackages -> "pm list packages -3"
        SafeAdbCommand.Probe -> "echo art-optimizer-ready"
        SafeAdbCommand.DeviceId -> "settings get secure android_id"
        SafeAdbCommand.Manufacturer -> "getprop ro.product.manufacturer"
        SafeAdbCommand.Model -> "getprop ro.product.model"
        SafeAdbCommand.AndroidRelease -> "getprop ro.build.version.release"
        SafeAdbCommand.Sdk -> "getprop ro.build.version.sdk"
        SafeAdbCommand.ShellUid -> "id -u"
        SafeAdbCommand.CompileHelp -> "cmd package help"
        SafeAdbCommand.ArtHelp -> "pm art help"
        is SafeAdbCommand.PackagePath -> "pm path ${command.packageId.value}"
        is SafeAdbCommand.PackageDump -> "dumpsys package ${command.packageId.value}"
        is SafeAdbCommand.ForceStop -> "am force-stop ${command.packageId.value}"
        is SafeAdbCommand.CompileSpeed -> "cmd package compile -m speed -f ${command.packageId.value}"
        is SafeAdbCommand.CompileSpeedProfile -> "cmd package compile -m speed-profile -f ${command.packageId.value}"
        is SafeAdbCommand.ArtDump -> "pm art dump ${command.packageId.value}"
        SafeAdbCommand.DeviceSnapshot ->
            "echo \"__PROBE__=art-optimizer-ready\"; echo \"__ID__=$(settings get secure android_id)\"; echo \"__MFR__=$(getprop ro.product.manufacturer)\"; echo \"__MDL__=$(getprop ro.product.model)\"; echo \"__REL__=$(getprop ro.build.version.release)\"; echo \"__SDK__=$(getprop ro.build.version.sdk)\""
        SafeAdbCommand.DexoptDump -> "dumpsys package dexopt"
        SafeAdbCommand.GrantSecureSettings -> "pm grant io.github.spike0en.artoptimizer android.permission.WRITE_SECURE_SETTINGS"
    }
}

data class ShellResult(val stdout: String, val stderr: String, val exitCode: Int?, val truncated: Boolean = false) {
    val succeeded: Boolean get() = exitCode == 0
    val output: String get() = stdout + stderr
}

object CapabilityProbe {
    // Some Android builds print complete package help yet return 255 for the help command.
    private val compileUsage = Regex("(?im)^[ \\t]*compile[ \\t]+\\[")

    fun supportsCompile(help: ShellResult?): Boolean =
        help != null && compileUsage.containsMatchIn(help.output)
}

interface SafeShell {
    suspend fun shell(command: SafeAdbCommand): ShellResult
}

/** Raw shell is exposed only to the explicit Advanced console use case. */
interface ConsoleShell {
    suspend fun shellRaw(command: String): ShellResult
}

data class InstalledPackage(val id: PackageId, val versionCode: Long?, val versionName: String?, val compilerFilter: String? = null)

object PackageOutputParser {
    private val versionCode = Regex("\\bversionCode=(\\d+)")
    private val versionName = Regex("\\bversionName=([^\\s]+)")

    fun thirdPartyPackages(output: String): List<PackageId> = output.lineSequence()
        .map(String::trim)
        .filter { it.startsWith("package:") }
        .mapNotNull { PackageId.parse(it.removePrefix("package:")) }
        .distinct()
        .toList()

    fun version(output: String): Pair<Long?, String?> =
        versionCode.find(output)?.groupValues?.get(1)?.toLongOrNull() to
            versionName.find(output)?.groupValues?.get(1)

    private val statusRegex = Regex("(?:\\[|\\b)status=([^]\\s]+)")
    private val compilerFilterRegex = Regex("(?im)compiler.?filter\\s*[:=]\\s*([^\\s]+)")
    private val packageHeaderRegex = Regex("^\\s*\\[([A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z0-9_]+)+)\\]\\s*$")

    private fun filterRank(status: String): Int = when (status) {
        "speed" -> 3
        "speed-profile" -> 2
        else -> 1
    }

    private fun isSecondaryDexHeader(line: String): Boolean =
        line.trimStart().startsWith("known secondary dex files:", ignoreCase = true)

    private fun primaryDexStatuses(output: String): List<String> = buildList {
        for (line in output.lineSequence()) {
            if (isSecondaryDexHeader(line)) break
            statusRegex.findAll(line).forEach { add(it.groupValues[1]) }
        }
    }

    fun compilerFilter(output: String): String? {
        val statuses = primaryDexStatuses(output)
        if (statuses.isNotEmpty()) {
            return statuses.reduce { weakest, next ->
                if (filterRank(next) < filterRank(weakest)) next else weakest
            }
        }
        return compilerFilterRegex.find(output)?.groupValues?.get(1)
    }

    fun parseDeviceSnapshot(output: String): DeviceProfile? {
        val values = mutableMapOf<String, String>()
        output.lineSequence().forEach { line ->
            val trimmed = line.trim()
            val sep = trimmed.indexOf('=')
            if (sep > 0 && trimmed.startsWith("__")) {
                val key = trimmed.substring(0, sep)
                val value = trimmed.substring(sep + 1).trim().take(120)
                values[key] = value
            }
        }
        if (values["__PROBE__"] != "art-optimizer-ready") return null
        val manufacturer = values["__MFR__"]?.takeIf { it.isNotBlank() } ?: return null
        val model = values["__MDL__"]?.takeIf { it.isNotBlank() } ?: return null
        val release = values["__REL__"]?.takeIf { it.isNotBlank() } ?: return null
        val sdk = values["__SDK__"]?.takeIf { it.isNotBlank() } ?: return null
        val stableId = values["__ID__"]?.takeUnless {
            it.isBlank() || it == "null" || it == "unknown"
        }
        return DeviceProfile(manufacturer, model, release, sdk, stableId)
    }

    fun bulkCompilerFilters(output: String): Map<PackageId, String> {
        val result = mutableMapOf<PackageId, String>()
        var currentPackage: PackageId? = null
        var weakestStatus: String? = null
        var inSecondaryDex = false

        fun flush() {
            val pkg = currentPackage ?: return
            val status = weakestStatus ?: return
            result[pkg] = status
        }

        output.lineSequence().forEach { line ->
            val header = packageHeaderRegex.matchEntire(line)
            if (header != null) {
                flush()
                currentPackage = PackageId.parse(header.groupValues[1])
                weakestStatus = null
                inSecondaryDex = false
                return@forEach
            }
            if (currentPackage == null) return@forEach
            if (isSecondaryDexHeader(line)) {
                inSecondaryDex = true
                return@forEach
            }
            if (inSecondaryDex) return@forEach
            statusRegex.findAll(line).forEach { match ->
                val status = match.groupValues[1]
                val current = weakestStatus
                if (current == null || filterRank(status) < filterRank(current)) {
                    weakestStatus = status
                }
            }
        }
        flush()
        return result
    }

    fun artReportsFilter(output: String, filter: CompilerFilter): Boolean {
        val statuses = primaryDexStatuses(output)
        if (statuses.isNotEmpty()) return statuses.all { it == filter.flag }
        return Regex("(?im)compiler.?filter\\s*[:=]\\s*${Regex.escape(filter.flag)}(?:\\s|$)").containsMatchIn(output)
    }

    fun artReportsSpeed(output: String): Boolean = artReportsFilter(output, CompilerFilter.SPEED)
}

enum class ValidationLevel { COMMAND, ART_STATE }
enum class OptimizationPhase { QUEUED, VALIDATING, READING, STOPPING, COMPILING, VERIFYING, COMPLETED, FAILED, SKIPPED }

data class OptimizationRecord(
    val packageId: PackageId,
    val optimizedVersionCode: Long?,
    val filter: String,
    val timestampMillis: Long,
    val result: String,
    val validationLevel: ValidationLevel,
    val lastSuccessfulAtMillis: Long? = if (result == "Success") timestampMillis else null,
)

fun updatedSinceOptimization(installedVersionCode: Long?, record: OptimizationRecord?): Boolean =
    installedVersionCode != null && record?.optimizedVersionCode != null &&
        installedVersionCode != record.optimizedVersionCode

fun needsOptimization(
    installed: InstalledPackage?,
    record: OptimizationRecord?,
    targetFilter: CompilerFilter = CompilerFilter.SPEED,
): Boolean {
    val live = installed?.compilerFilter
    if (targetFilter.isSatisfiedBy(live)) return false
    if (record == null) return true
    if (record.result != "Success") return false
    val versionUnchanged = !updatedSinceOptimization(installed?.versionCode, record)
    // Apps without a usage profile stay on verify after a successful speed-profile run.
    if (targetFilter == CompilerFilter.SPEED_PROFILE &&
        record.filter == CompilerFilter.SPEED_PROFILE.flag &&
        record.validationLevel == ValidationLevel.COMMAND &&
        versionUnchanged
    ) {
        return false
    }
    if (live != null) return true
    if (!targetFilter.isSatisfiedBy(record.filter)) return true
    return !versionUnchanged
}

fun pendingPackages(
    configured: List<PackageId>,
    installed: Collection<PackageId>,
    versions: Map<PackageId, InstalledPackage>,
    records: Map<PackageId, OptimizationRecord>,
    targetFilter: CompilerFilter = CompilerFilter.SPEED,
): List<PackageId> = configured.filter { id ->
    id in installed && needsOptimization(versions[id], records[id], targetFilter)
}

data class OptimizationEvent(
    val packageId: PackageId,
    val phase: OptimizationPhase,
    val completed: Int,
    val total: Int,
    val message: String = "",
    val record: OptimizationRecord? = null,
    val atMillis: Long = System.currentTimeMillis(),
    val connectionLost: Boolean = false,
)

fun terminalRecord(
    previous: OptimizationRecord?,
    event: OptimizationEvent,
    filter: CompilerFilter = CompilerFilter.SPEED,
): OptimizationRecord? {
    event.record?.let { return it }
    if (event.phase != OptimizationPhase.FAILED && event.phase != OptimizationPhase.SKIPPED) return null
    return OptimizationRecord(
        event.packageId,
        previous?.optimizedVersionCode,
        filter.flag,
        event.atMillis,
        "${event.phase}: ${event.message}".take(240),
        previous?.validationLevel ?: ValidationLevel.COMMAND,
        previous?.lastSuccessfulAtMillis,
    )
}

class ArtOptimizer(private val shell: SafeShell, private val now: () -> Long = System::currentTimeMillis) {
    fun optimize(
        packages: List<PackageId>,
        self: PackageId,
        filter: CompilerFilter = CompilerFilter.SPEED,
    ): Flow<OptimizationEvent> = flow {
        var completed = 0
        val selected = packages.distinct()
        for (id in selected) {
            var currentPhase = OptimizationPhase.QUEUED
            suspend fun event(phase: OptimizationPhase, message: String = "", record: OptimizationRecord? = null,
                connectionLost: Boolean = false) {
                currentPhase = phase
                emit(OptimizationEvent(id, phase, completed, selected.size, message, record, now(), connectionLost))
            }
            event(OptimizationPhase.QUEUED)
            try {
                event(OptimizationPhase.VALIDATING)
                if (id == self) {
                    completed++
                    event(OptimizationPhase.SKIPPED, "The optimizer cannot optimize itself")
                    continue
                }
                val path = shell.shell(SafeAdbCommand.PackagePath(id))
                if (!path.succeeded || !path.stdout.contains("package:")) {
                    completed++
                    event(OptimizationPhase.SKIPPED, "Package is not installed")
                    continue
                }
                event(OptimizationPhase.READING)
                val before = shell.shell(SafeAdbCommand.PackageDump(id))
                val (versionCode, _) = PackageOutputParser.version(before.stdout)
                event(OptimizationPhase.STOPPING)
                val stopped = shell.shell(SafeAdbCommand.ForceStop(id))
                if (!stopped.succeeded) {
                    completed++
                    event(OptimizationPhase.FAILED, "Force-stop failed: ${stopped.output.take(200)}")
                    continue
                }
                event(OptimizationPhase.COMPILING)
                val compileCommand = when (filter) {
                    CompilerFilter.SPEED -> SafeAdbCommand.CompileSpeed(id)
                    CompilerFilter.SPEED_PROFILE -> SafeAdbCommand.CompileSpeedProfile(id)
                }
                val compiled = shell.shell(compileCommand)
                if (!compiled.succeeded || Regex("(?i)\\bFailure\\b").containsMatchIn(compiled.output)) {
                    completed++
                    event(OptimizationPhase.FAILED, "Compilation failed: ${compiled.output.take(400)}")
                    continue
                }
                event(OptimizationPhase.VERIFYING)
                val after = shell.shell(SafeAdbCommand.PackageDump(id))
                val (afterVersion, _) = PackageOutputParser.version(after.stdout)
                if (versionCode != null && afterVersion != null && versionCode != afterVersion) {
                    completed++
                    event(OptimizationPhase.FAILED, "Target updated during compilation")
                    continue
                }
                val art = try {
                    shell.shell(SafeAdbCommand.ArtDump(id))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (lost: AdbConnectionException) {
                    throw lost
                } catch (_: Exception) {
                    null
                }
                val level = if (art?.succeeded == true && PackageOutputParser.artReportsFilter(art.output, filter))
                    ValidationLevel.ART_STATE else ValidationLevel.COMMAND
                val record = OptimizationRecord(id, afterVersion ?: versionCode, filter.flag, now(), "Success", level)
                val completionMessage = when {
                    level == ValidationLevel.ART_STATE -> "ART state verified"
                    filter == CompilerFilter.SPEED_PROFILE && art?.succeeded == true -> {
                        val actual = PackageOutputParser.compilerFilter(art.output)
                        if (actual != null && actual != filter.flag) "No usage profile yet ($actual)" else "Command validated"
                    }
                    else -> "Command validated"
                }
                completed++
                event(OptimizationPhase.COMPLETED, completionMessage, record)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (lost: AdbConnectionException) {
                val message = if (currentPhase == OptimizationPhase.COMPILING)
                    "Compilation interrupted with result unknown. Retry the connection, then optimize again."
                else "ADB connection lost during ${currentPhase.name.lowercase()}. Retry the connection."
                completed++
                event(OptimizationPhase.FAILED, message, connectionLost = true)
                return@flow
            } catch (error: Exception) {
                completed++
                event(OptimizationPhase.FAILED, error.message?.take(200) ?: "Operation failed")
            }
        }
    }
}

object ConsoleCommand {
    fun normalize(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("adb shell ", ignoreCase = true)) trimmed.substring(10).trim() else trimmed
    }
}

object ConsoleHistory {
    fun add(existing: List<String>, command: String): List<String> {
        val bounded = command.take(500)
        return (listOf(bounded) + existing.filterNot { it == bounded }).take(20)
    }
}
