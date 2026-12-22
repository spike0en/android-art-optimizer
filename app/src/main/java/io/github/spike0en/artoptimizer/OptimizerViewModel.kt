package io.github.spike0en.artoptimizer

import android.Manifest
import android.app.Application
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.flyfishxu.kadb.mdns.MdnsEndpoint
import com.flyfishxu.kadb.mdns.MdnsStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class ConnectionPhase {
    NOT_PAIRED, SEARCHING_PAIR, PAIRING, SEARCHING_CONNECT, CONNECTING,
    CONNECTED, AUTH_FAILED, WRONG_DEVICE, UNAVAILABLE, ERROR
}

@Immutable
data class UiState(
    val connection: ConnectionPhase = ConnectionPhase.NOT_PAIRED,
    val detail: String = "",
    val profile: DeviceProfile? = null,
    val pairingEndpoints: List<MdnsEndpoint> = emptyList(),
    val connectEndpoints: List<MdnsEndpoint> = emptyList(),
    val discoveryStatus: MdnsStatus = MdnsStatus.STOPPED,
    val network: LocalNetworkState = LocalNetworkState(),
    val endpoint: LocalAdbEndpoint? = null,
    val networkNotice: String = "",
    val pairingSession: PairingSessionState = PairingSessionState(),
    val configured: List<PackageId> = emptyList(),
    val installed: List<PackageId> = emptyList(),
    val systemApps: List<PackageId> = emptyList(),
    val versions: Map<PackageId, InstalledPackage> = emptyMap(),
    val appLabels: Map<PackageId, String> = emptyMap(),
    val records: Map<PackageId, OptimizationRecord> = emptyMap(),
    val activeEvent: OptimizationEvent? = null,
    val running: Boolean = false,
    val scanningArtState: Boolean = false,
    val scanProgress: Pair<Int, Int>? = null,
    val entryFeedback: String = "",
    val compileAvailable: Boolean = false,
    val artAvailable: Boolean = false,
    val shellUid: String = "",
    val consoleWarningAccepted: Boolean = false,
    val consoleRunning: Boolean = false,
    val consoleStartedAt: Long = 0L,
    val consoleOutput: String = "",
    val consoleResult: String = "",
    val consoleHistory: List<String> = emptyList(),
    val isPaired: Boolean = false,
    val darkMode: Boolean? = null,
    val secureSettingsGranted: Boolean = false,
    val allInstalled: Set<PackageId> = emptySet(),
    val compilerFilter: CompilerFilter = CompilerFilter.SPEED,
    val shizukuStatus: ShizukuStatus = ShizukuStatus.UNAVAILABLE,
)

private data class LocalPackageInventory(
    val userPackages: List<PackageId>,
    val systemPackages: List<PackageId>,
    val versions: Map<PackageId, InstalledPackage>,
    val labels: Map<PackageId, String>,
)

class OptimizerViewModel(application: Application) : AndroidViewModel(application) {
    private val transport: DeviceTransport = WirelessAdbTransport(application)
    private val shizuku: LocalShizukuBridge = AndroidShizukuBridge(application)
    private val persistence = AppPersistence(application)
    private val self = requireNotNull(PackageId.parse(application.packageName))
    private val isTvDevice = (application.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) ==
        Configuration.UI_MODE_TYPE_TELEVISION

    private fun isUsingShizuku(): Boolean = mutable.value.endpoint?.kind == AdbConnectionKind.SHIZUKU
    private fun activeSafeShell(): SafeShell = if (isUsingShizuku()) shizuku else transport
    private fun activeConsoleShell(): ConsoleShell = if (isUsingShizuku()) shizuku else transport

    private fun isUserApp(id: PackageId): Boolean {
        if (id == self) return false
        return runCatching {
            val appInfo = getApplication<Application>().packageManager.getApplicationInfo(id.value, 0)
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isUpdatedSystem = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            !isSystem && !isUpdatedSystem
        }.getOrDefault(false)
    }

    private val mutable = MutableStateFlow(UiState(
        configured = persistence.packages().filter { it != self },
        records = persistence.records(),
        versions = persistence.seenVersions(),
        profile = persistence.profile(),
        consoleWarningAccepted = persistence.consoleWarningAccepted,
        consoleHistory = persistence.history(),
        isPaired = persistence.paired && transport.hasCredential,
        darkMode = persistence.darkMode,
        secureSettingsGranted = application.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED,
        compilerFilter = persistence.compilerFilter ?: CompilerFilter.defaultForDevice(isTvDevice),
        shizukuStatus = shizuku.state.value,
    ))
    val state: StateFlow<UiState> = mutable.asStateFlow()
    private var connectionJob: Job? = null
    private var optimizationJob: Job? = null
    private var consoleJob: Job? = null
    private var refreshJob: Job? = null
    private var capabilityJob: Job? = null
    private var recoveryJob: Job? = null
    @Volatile private var cachedLocalInventory: LocalPackageInventory? = null
    @Volatile private var pausedWhileIdle = false

    init {
        tryEnableWirelessDebuggingIfAuthorized()
        val storedPackages = persistence.packages()
        val cleaned = storedPackages.filter { it != self }
        if (cleaned.size != storedPackages.size) {
            viewModelScope.launch(Dispatchers.IO) { persistence.savePackages(cleaned) }
        }
        viewModelScope.launch {
            val local = loadLocalInstalledInfo()
            if (local.userPackages.isNotEmpty() || local.systemPackages.isNotEmpty()) {
                val all = (local.userPackages + local.systemPackages).toSet()
                mutable.update { current ->
                    val mergedVersions = current.versions.toMutableMap()
                    local.versions.forEach { (id, info) ->
                        val existing = mergedVersions[id]
                        mergedVersions[id] = if (existing?.compilerFilter != null && info.compilerFilter == null) {
                            info.copy(compilerFilter = existing.compilerFilter)
                        } else {
                            existing ?: info
                        }
                    }
                    current.copy(
                        configured = cleaned,
                        installed = local.userPackages,
                        systemApps = local.systemPackages,
                        allInstalled = all,
                        versions = mergedVersions,
                        appLabels = local.labels + current.appLabels,
                    )
                }
            }
        }
        viewModelScope.launch {
            transport.discovery.collect { found ->
                mutable.update { it.copy(
                    discoveryStatus = found.status,
                    pairingEndpoints = found.pairDevices.filter(transport::isLocalEndpoint),
                    connectEndpoints = found.connectDevices.filter(transport::isLocalEndpoint),
                ) }
            }
        }
        viewModelScope.launch {
            PairingSessionStore.state.collect { session ->
                mutable.update { it.copy(pairingSession = session) }
                if (session.status == PairingStatus.PAIRED) {
                    mutable.update { it.copy(isPaired = true) }
                    retry()
                }
            }
        }
        viewModelScope.launch {
            var previous = transport.network.value
            mutable.update { it.copy(network = previous) }
            transport.network.collect { current ->
                val action = LocalConnectionPolicy.recovery(previous, current,
                    mutable.value.running || mutable.value.consoleRunning, persistence.paired && transport.hasCredential)
                previous = current
                mutable.update { it.copy(network = current,
                    pairingEndpoints = transport.discovery.value.pairDevices.filter(transport::isLocalEndpoint),
                    connectEndpoints = transport.discovery.value.connectDevices.filter(transport::isLocalEndpoint)) }
                if (action != NetworkRecovery.KEEP) networkChanged(action)
            }
        }
        viewModelScope.launch {
            shizuku.state.collect { status ->
                val wasShizuku = isUsingShizuku()
                val busy = mutable.value.running || mutable.value.consoleRunning
                mutable.update { it.copy(shizukuStatus = status) }
                if (status == ShizukuStatus.READY && !wasShizuku && !busy) {
                    retry()
                } else if (status == ShizukuStatus.UNAVAILABLE && wasShizuku) {
                    shizuku.disconnect()
                    connectionLost("Shizuku service stopped. Start Shizuku or connect over Wireless Debugging.")
                }
            }
        }
        if (shizuku.state.value == ShizukuStatus.READY ||
            (persistence.paired && transport.hasCredential) ||
            transport.network.value.hasEthernet
        ) {
            if (shizuku.state.value != ShizukuStatus.READY) tryEnableWirelessDebuggingIfAuthorized()
            retry()
        } else {
            mutable.update { it.copy(connection = ConnectionPhase.NOT_PAIRED) }
        }
    }

    private fun tryEnableWirelessDebuggingIfAuthorized() {
        val app = getApplication<Application>()
        try {
            if (app.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED) {
                val enabled = Settings.Global.getInt(app.contentResolver, "adb_wifi_enabled", 0)
                if (enabled == 0) {
                    Settings.Global.putInt(app.contentResolver, "adb_wifi_enabled", 1)
                }
            }
        } catch (_: Exception) {}
    }

    private fun tryDisableWirelessDebuggingIfAuthorized() {
        val app = getApplication<Application>()
        try {
            if (app.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED) {
                Settings.Global.putInt(app.contentResolver, "adb_wifi_enabled", 0)
            }
        } catch (_: Exception) {}
    }

    private suspend fun loadLocalInstalledInfo(): LocalPackageInventory = withContext(Dispatchers.IO) {
        val pm = getApplication<Application>().packageManager
        runCatching {
            val packages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0))
            } else {
                pm.getInstalledPackages(0)
            }
            val userIds = mutableListOf<PackageId>()
            val systemIds = mutableListOf<PackageId>()
            val versions = mutableMapOf<PackageId, InstalledPackage>()
            val labels = mutableMapOf<PackageId, String>()
            for (info in packages) {
                val appInfo = info.applicationInfo ?: continue
                val id = PackageId.parse(info.packageName) ?: continue
                if (id == self) continue
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isUpdatedSystem = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                if (isSystem || isUpdatedSystem) {
                    systemIds += id
                } else {
                    userIds += id
                }
                val code = info.longVersionCode
                val name = info.versionName.orEmpty().ifBlank { "unknown" }
                versions[id] = InstalledPackage(id, code, name, compilerFilter = null)
                val label = pm.getApplicationLabel(appInfo).toString()
                if (label.isNotBlank() && label != id.value) {
                    labels[id] = label
                }
            }
            LocalPackageInventory(
                userIds.sortedBy { (labels[it] ?: it.value).lowercase() },
                systemIds.sortedBy { (labels[it] ?: it.value).lowercase() },
                versions,
                labels,
            ).also { cachedLocalInventory = it }
        }.getOrDefault(LocalPackageInventory(emptyList(), emptyList(), emptyMap(), emptyMap()))
    }

    private fun networkChanged(action: NetworkRecovery) {
        if (isUsingShizuku()) return
        recoveryJob?.cancel()
        recoveryJob = viewModelScope.launch {
            val interrupted = action == NetworkRecovery.STOP_AND_RECONNECT
            connectionJob?.cancel()
            refreshJob?.cancel()
            capabilityJob?.cancel()
            transport.disconnect()
            optimizationJob?.cancel()
            consoleJob?.cancel()
            mutable.update { it.copy(connection = ConnectionPhase.UNAVAILABLE, endpoint = null,
                activeEvent = if (interrupted) null else it.activeEvent,
                compileAvailable = false, artAvailable = false, shellUid = "",
                detail = "Network changed. Detecting the local ADB connection.",
                networkNotice = if (interrupted) "The network changed during an operation. Check the result and run it again after reconnecting." else it.networkNotice) }
            // Join before reconnecting so a cancelled command or batch is never replayed.
            optimizationJob?.join()
            consoleJob?.join()
            if (transport.network.value.addresses().isNotEmpty()) retry()
            else mutable.update { it.copy(detail = "No local network found. Connect Wi-Fi or Ethernet to reconnect automatically.") }
        }
    }

    fun requestShizukuPermission() {
        shizuku.requestPermission()
    }

    fun retry() {
        if (mutable.value.running || mutable.value.consoleRunning) return
        refreshJob?.cancel()
        capabilityJob?.cancel()
        transport.disconnect()
        shizuku.disconnect()
        connectionJob?.cancel()
        connectionJob = viewModelScope.launch {
            if (shizuku.state.value == ShizukuStatus.READY) {
                mutable.update { it.copy(connection = ConnectionPhase.CONNECTING, endpoint = null,
                    detail = "Connecting via Shizuku...") }
                try {
                    val profile = shizuku.connect()
                    transport.stopDiscovery()
                    val shizukuEndpoint = LocalAdbEndpoint("Shizuku", "local-binder", 0, AdbConnectionKind.SHIZUKU)
                    persistence.saveProfile(profile)
                    mutable.update { it.copy(connection = ConnectionPhase.CONNECTED, profile = profile,
                        endpoint = shizukuEndpoint,
                        detail = "Connected via Shizuku. Works without Wi-Fi.") }
                    probeCapabilities().join()
                    refreshApps().join()
                    return@launch
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    shizuku.disconnect()
                }
            }
            tryEnableWirelessDebuggingIfAuthorized()
            if ((!persistence.paired || !transport.hasCredential) && !transport.network.value.hasEthernet) {
                val shizukuPending = shizuku.state.value == ShizukuStatus.PERMISSION_REQUIRED
                mutable.update { it.copy(
                    connection = if (shizuku.state.value == ShizukuStatus.READY) ConnectionPhase.UNAVAILABLE else ConnectionPhase.NOT_PAIRED,
                    detail = if (shizukuPending) {
                        "Shizuku is running on this device. Authorize Shizuku to optimize without Wi-Fi, or pair Wireless Debugging below."
                    } else it.detail,
                ) }
                return@launch
            }
            connectToDiscovered(persistence.profile())
        }
    }

    fun startPairing(mode: PairingMode) {
        runCatching { PairingService.start(getApplication(), mode) }
            .onFailure { mutable.update { it.copy(detail = "Could not start pairing service") } }
    }

    fun stopPairing() {
        runCatching { PairingService.stop(getApplication()) }
    }

    private suspend fun connectToDiscovered(saved: DeviceProfile?) {
        tryEnableWirelessDebuggingIfAuthorized()
        val wired = transport.network.value.hasEthernet
        transport.startDiscovery()
        mutable.update { it.copy(connection = ConnectionPhase.SEARCHING_CONNECT, endpoint = null,
            detail = if (wired) "Ethernet detected. Enable USB debugging on TVs that use it for network ADB, and accept Android's authorization prompt if shown."
                else "Searching for Wireless Debugging") }
        val endpoints = try {
            withTimeoutOrNull(20_000) {
                combine(transport.discovery, transport.network) { discovery, network ->
                    LocalConnectionPolicy.candidates(network, discovery.connectDevices.map {
                        LocalAdbEndpoint(it.name, it.host, it.port, AdbConnectionKind.TLS)
                    }.filter { persistence.paired && transport.hasCredential })
                }.first { it.isNotEmpty() }
            }
        } finally {
            transport.stopDiscovery()
        }
        if (endpoints.isNullOrEmpty()) {
            mutable.update { it.copy(connection = ConnectionPhase.UNAVAILABLE,
                detail = "No modern Wireless Debugging endpoint found. Enable Wireless Debugging and retry.") }
            return
        }
        var wrongDevice = false
        for (endpoint in endpoints) {
            mutable.update { it.copy(connection = ConnectionPhase.CONNECTING,
                detail = if (endpoint.kind == AdbConnectionKind.ETHERNET_TCP)
                    "Connecting over Ethernet. Enable USB debugging and accept this app's Android authorization prompt if shown."
                else "Connecting to Wireless Debugging on local network...") }
            try {
                val profile = transport.connect(endpoint)
                if (saved != null && !profile.matches(saved)) {
                    wrongDevice = true
                    transport.disconnect()
                    continue
                }
                persistence.saveProfile(profile)
                persistence.paired = true
                mutable.update { it.copy(connection = ConnectionPhase.CONNECTED, profile = profile,
                    endpoint = endpoint, isPaired = true,
                    detail = "Connected over ${LocalConnectionPolicy.connectionLabel(endpoint, transport.network.value)}. " +
                        if (profile.strongIdentity) "Device identity verified." else "Verified by model and API only.") }
                probeCapabilities().join()
                refreshApps().join()
                return
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                transport.disconnect()
            }
        }
        mutable.update { it.copy(connection = if (wrongDevice) ConnectionPhase.WRONG_DEVICE
                else if (wired) ConnectionPhase.UNAVAILABLE else ConnectionPhase.AUTH_FAILED,
            detail = if (wrongDevice) "Discovered device did not match the saved profile"
                else if (wired) "Ethernet ADB unavailable or not authorized. Enable USB debugging in Developer Options, accept Android's authorization prompt, then Retry. Some devices do not expose ADB over Ethernet."
                else "Could not authenticate. Retry or Pair Again if authorization was revoked.") }
    }

    fun disconnectAndTurnOffWirelessDebugging() {
        val wasShizuku = isUsingShizuku()
        recoveryJob?.cancel()
        connectionJob?.cancel()
        refreshJob?.cancel()
        capabilityJob?.cancel()
        optimizationJob?.cancel()
        consoleJob?.cancel()
        if (wasShizuku) {
            shizuku.disconnect()
        } else {
            transport.stopDiscovery()
            transport.disconnect()
            tryDisableWirelessDebuggingIfAuthorized()
        }
        mutable.update { it.copy(
            connection = ConnectionPhase.UNAVAILABLE,
            endpoint = null,
            compileAvailable = false,
            artAvailable = false,
            shellUid = "",
            detail = if (wasShizuku) "Disconnected from Shizuku." else "Disconnected. Wireless debugging turned off.",
        ) }
    }

    fun pairAgain() {
        recoveryJob?.cancel()
        stopPairing()
        connectionJob?.cancel()
        optimizationJob?.cancel()
        consoleJob?.cancel()
        refreshJob?.cancel()
        capabilityJob?.cancel()
        try {
            transport.stopDiscovery()
            transport.forgetCredential()
            persistence.paired = false
            persistence.saveProfile(null)
            PairingSessionStore.update(PairingSessionState())
        } catch (_: Exception) {
            mutable.update { it.copy(connection = ConnectionPhase.ERROR,
                detail = "Could not clear the pairing credential. Retry Pair Again.") }
            return
        }
        val local = cachedLocalInventory ?: LocalPackageInventory(emptyList(), emptyList(), emptyMap(), emptyMap())
        val all = (local.userPackages + local.systemPackages).toSet()
        mutable.update { it.copy(connection = ConnectionPhase.NOT_PAIRED, profile = null,
            endpoint = null, isPaired = false,
            compileAvailable = false, artAvailable = false, shellUid = "",
            installed = local.userPackages, systemApps = local.systemPackages,
            allInstalled = all,
            versions = local.versions, appLabels = local.labels,
            detail = "Choose a pairing method below, then open the Wireless Debugging pairing-code dialog.") }
        viewModelScope.launch {
            val fresh = loadLocalInstalledInfo()
            val freshAll = (fresh.userPackages + fresh.systemPackages).toSet()
            mutable.update { it.copy(
                installed = fresh.userPackages,
                systemApps = fresh.systemPackages,
                allInstalled = freshAll,
                versions = fresh.versions,
                appLabels = fresh.labels,
            ) }
        }
        if (transport.network.value.hasEthernet) retry()
    }

    fun refreshApps(targetsOverride: List<PackageId>? = null): Job {
        refreshJob?.takeIf { it.isActive && targetsOverride == null }?.let { return it }
        return viewModelScope.launch {
            val local = if (targetsOverride != null && cachedLocalInventory != null) {
                cachedLocalInventory!!
            } else {
                loadLocalInstalledInfo()
            }
            if (local.userPackages.isNotEmpty() || local.systemPackages.isNotEmpty()) {
                val all = (local.userPackages + local.systemPackages).toSet()
                mutable.update { current ->
                    val merged = current.versions.toMutableMap()
                    local.versions.forEach { (id, info) ->
                        val existing = merged[id]
                        merged[id] = if (existing?.compilerFilter != null) {
                            info.copy(compilerFilter = existing.compilerFilter)
                        } else {
                            info
                        }
                    }
                    current.copy(
                        installed = local.userPackages,
                        systemApps = local.systemPackages,
                        allInstalled = all,
                        versions = merged,
                        appLabels = local.labels + current.appLabels,
                    )
                }
            }
            if (mutable.value.connection != ConnectionPhase.CONNECTED) return@launch
            try {
                val cleanInstalled: List<PackageId>
                val cleanSystem: List<PackageId>
                if (targetsOverride == null) {
                    val response = activeSafeShell().shell(SafeAdbCommand.ListThirdPartyPackages)
                    val discoveredUser = if (response.succeeded) {
                        PackageOutputParser.thirdPartyPackages(response.stdout).filter(::isUserApp)
                    } else emptyList()
                    cleanInstalled = (local.userPackages + discoveredUser).distinct()
                    cleanSystem = local.systemPackages.distinct()
                } else {
                    cleanInstalled = local.userPackages
                    cleanSystem = local.systemPackages
                }
                val cleanConfigured = mutable.value.configured.filter { it != self }
                if (cleanConfigured.size != mutable.value.configured.size) {
                    withContext(Dispatchers.IO) { persistence.savePackages(cleanConfigured) }
                }
                val allKnown = (cleanInstalled + cleanSystem).toSet()
                val requested = targetsOverride?.filter { it in allKnown } ?: cleanConfigured.filter { it in allKnown }
                val versions = mutable.value.versions.toMutableMap()

                if (requested.isNotEmpty()) {
                    mutable.update { it.copy(scanningArtState = true, scanProgress = 0 to requested.size) }
                }

                val bulkFilters = runCatching {
                    val dump = activeSafeShell().shell(SafeAdbCommand.DexoptDump)
                    if (dump.succeeded) PackageOutputParser.bulkCompilerFilters(dump.stdout) else emptyMap()
                }.getOrElse { error ->
                    if (error is CancellationException || error is AdbConnectionException) throw error
                    emptyMap()
                }

                val fallbackTargets = mutableListOf<PackageId>()
                for (id in requested) {
                    val bulkFilter = bulkFilters[id]
                    val localInfo = local.versions[id]
                    val existing = versions[id]
                    val code = localInfo?.versionCode ?: existing?.versionCode
                    val name = localInfo?.versionName ?: existing?.versionName
                    if (bulkFilter != null && code != null) {
                        versions[id] = InstalledPackage(id, code, name, bulkFilter)
                    } else {
                        fallbackTargets += id
                    }
                }

                val bulkDone = requested.size - fallbackTargets.size
                if (fallbackTargets.isEmpty()) {
                    if (requested.isNotEmpty()) {
                        mutable.update { it.copy(
                            scanProgress = requested.size to requested.size,
                            versions = versions.toMap(),
                        ) }
                    }
                } else {
                    mutable.update { it.copy(
                        scanProgress = bulkDone to requested.size,
                        versions = versions.toMap(),
                    ) }
                    fallbackTargets.forEachIndexed { index, id ->
                        try {
                            val dump = activeSafeShell().shell(SafeAdbCommand.PackageDump(id))
                            if (dump.succeeded) {
                                val (code, name) = PackageOutputParser.version(dump.stdout)
                                val filter = PackageOutputParser.compilerFilter(dump.stdout) ?: bulkFilters[id]
                                versions[id] = InstalledPackage(
                                    id,
                                    code ?: versions[id]?.versionCode,
                                    name ?: versions[id]?.versionName,
                                    filter,
                                )
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (lost: AdbConnectionException) {
                            throw lost
                        } catch (_: Exception) {}
                        mutable.update { it.copy(
                            scanProgress = (bulkDone + index + 1) to requested.size,
                            versions = versions.toMap(),
                        ) }
                    }
                }

                val snapshot = versions.toMap()
                withContext(Dispatchers.IO) { persistence.saveSeenVersions(snapshot) }
                mutable.update { current ->
                    current.copy(
                        installed = cleanInstalled,
                        systemApps = cleanSystem,
                        allInstalled = allKnown,
                        configured = cleanConfigured,
                        versions = snapshot,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (lost: AdbConnectionException) {
                connectionLost(lost.message.orEmpty())
            } catch (_: Exception) {
                mutable.update { current -> if (current.connection == ConnectionPhase.CONNECTED)
                    current.copy(detail = "Connected, but package discovery failed. Retry refresh.") else current }
            } finally {
                mutable.update { it.copy(scanningArtState = false, scanProgress = null) }
            }
        }.also { refreshJob = it }
    }

    private fun probeCapabilities() = viewModelScope.launch {
        try {
            val shell = activeSafeShell()
            val compile = shell.shell(SafeAdbCommand.CompileHelp)
            // OEMs may support dump while rejecting the undocumented `art help` sub-command.
            val art = shell.shell(SafeAdbCommand.ArtDump(self))
            val uid = shell.shell(SafeAdbCommand.ShellUid).stdout.trim()
            val app = getApplication<Application>()
            var secureGranted = app.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
            if (!secureGranted) {
                shell.shell(SafeAdbCommand.GrantSecureSettings)
                secureGranted = app.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED
            }
            mutable.update { if (it.connection != ConnectionPhase.CONNECTED) it else it.copy(
                compileAvailable = CapabilityProbe.supportsCompile(compile),
                artAvailable = art.succeeded,
                shellUid = uid.take(20),
                secureSettingsGranted = secureGranted,
            ) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (lost: AdbConnectionException) {
            connectionLost(lost.message.orEmpty())
        }
    }.also { capabilityJob = it }

    private fun connectionLost(message: String) {
        mutable.update { it.copy(connection = ConnectionPhase.UNAVAILABLE, endpoint = null, compileAvailable = false,
            artAvailable = false, shellUid = "", detail = message) }
    }

    fun addPackages(raw: String) {
        val parsed = PackageIdParser.parseCsv(raw)
        val existing = mutable.value.configured.filter { it != self }
        val valid = parsed.valid.filter { it != self }
        val newlyAdded = valid.filter { it !in existing }
        val combined = (existing + valid).distinct()
        viewModelScope.launch(Dispatchers.IO) { persistence.savePackages(combined) }
        val selfRejected = parsed.valid.any { it == self }
        val feedback = when {
            selfRejected -> "The optimizer cannot optimize itself"
            parsed.invalid.isNotEmpty() -> "Rejected: ${parsed.invalid.joinToString().take(180)}"
            newlyAdded.isNotEmpty() -> if (newlyAdded.size == 1) "Added 1 app" else "Added ${newlyAdded.size} apps"
            valid.isNotEmpty() -> "Already in configured list"
            else -> "No valid packages entered"
        }
        mutable.update { it.copy(configured = combined, entryFeedback = feedback) }
        if (newlyAdded.isNotEmpty()) {
            refreshApps(targetsOverride = if (cachedLocalInventory != null) newlyAdded else null)
        }
    }

    fun removePackage(id: PackageId) {
        val remaining = mutable.value.configured - id
        viewModelScope.launch(Dispatchers.IO) { persistence.savePackages(remaining) }
        mutable.update { it.copy(configured = remaining) }
    }

    fun clearConfigured() {
        if (mutable.value.running) return
        viewModelScope.launch(Dispatchers.IO) { persistence.savePackages(emptyList()) }
        mutable.update { it.copy(configured = emptyList()) }
    }

    fun setCompilerFilter(filter: CompilerFilter) {
        if (mutable.value.running) return
        persistence.compilerFilter = filter
        mutable.update { it.copy(compilerFilter = filter) }
    }

    fun optimize(ids: List<PackageId>) {
        if (mutable.value.connection != ConnectionPhase.CONNECTED || !mutable.value.compileAvailable ||
            mutable.value.running || mutable.value.consoleRunning) return
        val distinctIds = ids.distinct()
        val activeFilter = mutable.value.compilerFilter
        mutable.update { it.copy(running = true, activeEvent = null) }
        optimizationJob = viewModelScope.launch {
            try {
                ArtOptimizer(activeSafeShell()).optimize(distinctIds, self, activeFilter).collect { event ->
                    var recordsToPersist: Map<PackageId, OptimizationRecord>? = null
                    mutable.update { current ->
                        val latest = terminalRecord(current.records[event.packageId], event, activeFilter)
                        val records = if (latest != null) {
                            (current.records + (event.packageId to latest)).also { recordsToPersist = it }
                        } else current.records
                        val versions = if (event.phase == OptimizationPhase.COMPLETED &&
                            latest?.result == "Success" &&
                            latest.validationLevel == ValidationLevel.ART_STATE
                        ) {
                            val existing = current.versions[event.packageId]
                            val updated = (existing ?: InstalledPackage(event.packageId, latest.optimizedVersionCode, null))
                                .copy(compilerFilter = activeFilter.flag)
                            current.versions + (event.packageId to updated)
                        } else current.versions
                        current.copy(activeEvent = event, records = records, versions = versions)
                    }
                    recordsToPersist?.let { snapshot ->
                        withContext(Dispatchers.IO) { persistence.saveRecords(snapshot) }
                    }
                    if (event.connectionLost) connectionLost(event.message)
                }
                if (mutable.value.connection == ConnectionPhase.CONNECTED) {
                    refreshApps(targetsOverride = distinctIds)
                }
            } finally {
                mutable.update { it.copy(running = false) }
            }
        }
    }

    fun optimizeNeeded() {
        val activeFilter = mutable.value.compilerFilter
        val pending = pendingPackages(
            mutable.value.configured,
            mutable.value.allInstalled,
            mutable.value.versions,
            mutable.value.records,
            activeFilter,
        )
        if (pending.isEmpty()) {
            mutable.update { it.copy(entryFeedback = "All configured apps meet ${activeFilter.flag}.") }
            return
        }
        optimize(pending)
    }

    fun toggleTheme(isDark: Boolean) {
        val next = !isDark
        persistence.darkMode = next
        mutable.update { it.copy(darkMode = next) }
    }

    fun acceptConsoleWarning() {
        persistence.consoleWarningAccepted = true
        mutable.update { it.copy(consoleWarningAccepted = true) }
    }

    fun runConsole(raw: String) {
        if (!mutable.value.consoleWarningAccepted || mutable.value.connection != ConnectionPhase.CONNECTED ||
            mutable.value.consoleRunning || mutable.value.running) return
        val command = ConsoleCommand.normalize(raw)
        if (command.startsWith("adb ", ignoreCase = true)) {
            mutable.update { it.copy(consoleResult = "Only adb shell commands are supported") }
            return
        }
        if (command.isBlank() || command.length > 2_000) {
            mutable.update { it.copy(consoleResult = "Enter a command of at most 2,000 characters") }
            return
        }
        persistence.addHistory(command)
        mutable.update { it.copy(consoleRunning = true, consoleStartedAt = System.currentTimeMillis(),
            consoleOutput = "", consoleResult = "Running", consoleHistory = persistence.history()) }
        consoleJob = viewModelScope.launch {
            try {
                val response = activeConsoleShell().shellRaw(command)
                val output = buildString {
                    if (response.stdout.isNotEmpty()) append("stdout:\n").append(response.stdout.take(64_000))
                    if (response.stderr.isNotEmpty()) append("\nstderr:\n").append(response.stderr.take(16_000))
                }.take(80_000)
                mutable.update { it.copy(consoleOutput = output,
                    consoleResult = if (response.truncated) "Output limit reached. Command stopped."
                        else response.exitCode?.let { code -> "Exit code: $code" } ?: "Exit code unavailable") }
            } catch (_: CancellationException) {
                mutable.update { it.copy(consoleResult = "Cancelled") }
            } catch (lost: AdbConnectionException) {
                connectionLost(lost.message.orEmpty())
                mutable.update { it.copy(consoleResult = lost.message.orEmpty()) }
            } catch (_: Exception) {
                mutable.update { it.copy(consoleResult = "Command failed or timed out") }
            } finally {
                mutable.update { it.copy(consoleRunning = false) }
            }
        }
    }

    fun cancelConsole() {
        if (isUsingShizuku()) shizuku.cancelRaw() else transport.cancelRaw()
        consoleJob?.cancel()
        connectionLost("Console cancelled. Retry the connection before running another command.")
    }
    fun clearConsoleOutput() { mutable.update { it.copy(consoleOutput = "", consoleResult = "") } }
    fun clearConsoleHistory() {
        persistence.clearHistory()
        mutable.update { it.copy(consoleHistory = emptyList()) }
    }

    fun onAppBackgrounded() {
        val activeWork = mutable.value.running ||
            mutable.value.consoleRunning ||
            mutable.value.pairingSession.status in setOf(
                PairingStatus.STARTING,
                PairingStatus.READY,
                PairingStatus.PAIRING,
            )
        if (activeWork) return
        recoveryJob?.cancel()
        connectionJob?.cancel()
        refreshJob?.cancel()
        capabilityJob?.cancel()
        transport.stopDiscovery()
        transport.disconnect()
        shizuku.disconnect()
        cachedLocalInventory = null
        pausedWhileIdle = true
        mutable.update {
            it.copy(
                connection = ConnectionPhase.UNAVAILABLE,
                endpoint = null,
                compileAvailable = false,
                artAvailable = false,
                shellUid = "",
            )
        }
    }

    fun onAppForegrounded() {
        if (!pausedWhileIdle) return
        pausedWhileIdle = false
        retry()
    }

    override fun onCleared() {
        shizuku.close()
        transport.close()
        super.onCleared()
    }
}
