package io.github.spike0en.artoptimizer

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import rikka.shizuku.Shizuku
import java.util.concurrent.atomic.AtomicReference

enum class ShizukuStatus { UNAVAILABLE, PERMISSION_REQUIRED, READY }

interface LocalShizukuBridge : SafeShell, ConsoleShell, AutoCloseable {
    val state: StateFlow<ShizukuStatus>
    fun requestPermission()
    suspend fun connect(): DeviceProfile
    fun disconnect()
    fun cancelRaw()
}

/** Binds ShizukuShellService over local Binder so optimization works without Wi-Fi. */
class AndroidShizukuBridge(context: Context) : LocalShizukuBridge {
    private val appContext = context.applicationContext
    private val mutableState = MutableStateFlow(ShizukuStatus.UNAVAILABLE)
    override val state: StateFlow<ShizukuStatus> = mutableState.asStateFlow()

    private val boundService = AtomicReference<IShellUserService?>()
    private val pendingConnection = AtomicReference<CompletableDeferred<IShellUserService>?>()

    private val serviceArgs = Shizuku.UserServiceArgs(
        ComponentName(appContext.packageName, ShizukuShellService::class.java.name),
    )
        .daemon(false)
        .processNameSuffix("shizuku_shell")
        .debuggable(false)
        .version(1)

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val stub = service?.let { IShellUserService.Stub.asInterface(it) }
            if (stub != null) {
                boundService.set(stub)
                pendingConnection.getAndSet(null)?.complete(stub)
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            boundService.set(null)
            pendingConnection.getAndSet(null)?.completeExceptionally(
                AdbConnectionException("Shizuku shell service disconnected."),
            )
            refreshStatus()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener { refreshStatus() }
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        boundService.set(null)
        pendingConnection.getAndSet(null)?.completeExceptionally(
            AdbConnectionException("Shizuku service stopped."),
        )
        mutableState.value = ShizukuStatus.UNAVAILABLE
    }
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, _ ->
        if (requestCode == REQUEST_CODE) refreshStatus()
    }

    init {
        runCatching { Shizuku.addBinderReceivedListenerSticky(binderReceivedListener) }
        runCatching { Shizuku.addBinderDeadListener(binderDeadListener) }
        runCatching { Shizuku.addRequestPermissionResultListener(permissionListener) }
        refreshStatus()
    }

    private fun refreshStatus() {
        val next = runCatching {
            when {
                !Shizuku.pingBinder() || Shizuku.isPreV11() -> ShizukuStatus.UNAVAILABLE
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> ShizukuStatus.READY
                else -> ShizukuStatus.PERMISSION_REQUIRED
            }
        }.getOrDefault(ShizukuStatus.UNAVAILABLE)
        mutableState.value = next
    }

    override fun requestPermission() {
        runCatching {
            if (Shizuku.pingBinder() && !Shizuku.isPreV11()) {
                Shizuku.requestPermission(REQUEST_CODE)
            }
        }
    }

    override suspend fun connect(): DeviceProfile = withContext(Dispatchers.IO) {
        refreshStatus()
        if (mutableState.value != ShizukuStatus.READY) {
            throw AdbConnectionException("Shizuku is not ready or authorized.")
        }
        val service = ensureBound()
        val snapshot = runCatching {
            executeRaw(service, SafeCommandRenderer.render(SafeAdbCommand.DeviceSnapshot), 15_000L, 400_000)
        }.getOrNull()
        val parsed = if (snapshot != null && snapshot.succeeded) {
            PackageOutputParser.parseDeviceSnapshot(snapshot.output)
        } else null
        if (parsed != null) return@withContext parsed

        val probe = executeRaw(service, SafeCommandRenderer.render(SafeAdbCommand.Probe), 10_000L, 400_000)
        check(probe.succeeded && probe.output.trim() == "art-optimizer-ready") {
            "Shizuku shell probe failed"
        }
        fun prop(cmd: SafeAdbCommand): String =
            executeRaw(service, SafeCommandRenderer.render(cmd), 10_000L, 400_000).output.trim().take(120)
        val id = prop(SafeAdbCommand.DeviceId).takeUnless {
            it.isBlank() || it == "null" || it == "unknown"
        }
        DeviceProfile(
            prop(SafeAdbCommand.Manufacturer),
            prop(SafeAdbCommand.Model),
            prop(SafeAdbCommand.AndroidRelease),
            prop(SafeAdbCommand.Sdk),
            id,
        )
    }

    private suspend fun ensureBound(): IShellUserService {
        boundService.get()?.let { existing ->
            if (runCatching { existing.asBinder().pingBinder() }.getOrDefault(false)) {
                return existing
            }
            boundService.set(null)
        }
        val deferred = CompletableDeferred<IShellUserService>()
        pendingConnection.getAndSet(deferred)?.cancel()
        withContext(Dispatchers.Main) {
            runCatching {
                Shizuku.bindUserService(serviceArgs, serviceConnection)
            }.onFailure { error ->
                pendingConnection.compareAndSet(deferred, null)
                deferred.completeExceptionally(
                    AdbConnectionException(error.message ?: "Could not bind Shizuku shell service."),
                )
            }
        }
        return try {
            withTimeout(10_000L) { deferred.await() }
        } catch (error: Exception) {
            pendingConnection.compareAndSet(deferred, null)
            throw AdbConnectionException(error.message ?: "Timed out binding Shizuku shell service.")
        }
    }

    private fun executeRaw(
        service: IShellUserService,
        command: String,
        timeoutMillis: Long,
        maxOutputBytes: Int,
    ): ShellResult {
        val result = try {
            service.runCommand(command, timeoutMillis, maxOutputBytes)
        } catch (error: Exception) {
            boundService.set(null)
            refreshStatus()
            throw AdbConnectionException(error.message ?: "Shizuku shell call failed.")
        }
        if (result == null || result.size < 4) {
            throw AdbConnectionException("Shizuku shell returned an empty response.")
        }
        val exitCode = result[0].toIntOrNull()
        val truncated = result[3] == "1"
        return ShellResult(result[1], result[2], exitCode, truncated)
    }

    override suspend fun shell(command: SafeAdbCommand): ShellResult = withContext(Dispatchers.IO) {
        val service = boundService.get() ?: throw AdbConnectionException("Shizuku shell is not connected.")
        val timeout = if (command is SafeAdbCommand.CompileSpeed || command is SafeAdbCommand.CompileSpeedProfile) {
            300_000L
        } else {
            30_000L
        }
        executeRaw(service, SafeCommandRenderer.render(command), timeout, 400_000)
    }

    override suspend fun shellRaw(command: String): ShellResult = withContext(Dispatchers.IO) {
        val service = boundService.get() ?: throw AdbConnectionException("Shizuku shell is not connected.")
        executeRaw(service, command, 30_000L, 80_000)
    }

    override fun cancelRaw() {
        runCatching { boundService.get()?.cancelRunning() }
    }

    override fun disconnect() {
        pendingConnection.getAndSet(null)?.cancel()
        boundService.set(null)
        runCatching { Shizuku.unbindUserService(serviceArgs, serviceConnection, true) }
    }

    override fun close() {
        disconnect()
        runCatching { Shizuku.removeBinderReceivedListener(binderReceivedListener) }
        runCatching { Shizuku.removeBinderDeadListener(binderDeadListener) }
        runCatching { Shizuku.removeRequestPermissionResultListener(permissionListener) }
    }

    private companion object {
        const val REQUEST_CODE = 1001
    }
}
