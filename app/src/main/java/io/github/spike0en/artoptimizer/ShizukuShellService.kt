package io.github.spike0en.artoptimizer

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.system.exitProcess

/** Executed inside Shizuku's shell process to run allow-listed or console commands over Binder. */
class ShizukuShellService : IShellUserService.Stub() {
    private val activeProcess = AtomicReference<Process?>()

    override fun runCommand(command: String, timeoutMillis: Long, maxOutputBytes: Int): Array<String> {
        val process = try {
            ProcessBuilder("sh", "-c", command).start()
        } catch (error: Exception) {
            return arrayOf("-1", "", error.message.orEmpty().take(400), "0")
        }
        activeProcess.set(process)
        val truncated = AtomicBoolean(false)
        val destroyOnCap = maxOutputBytes <= 80_000
        val stderrCap = minOf(maxOutputBytes, 32_768).coerceAtLeast(1_024)
        val stdoutBuf = ByteArrayOutputStream()
        val stderrBuf = ByteArrayOutputStream()

        fun readerThread(stream: InputStream, target: ByteArrayOutputStream, cap: Int, name: String): Thread =
            Thread({
                val chunk = ByteArray(4_096)
                try {
                    while (true) {
                        val read = stream.read(chunk)
                        if (read <= 0) break
                        val remaining = cap - target.size()
                        if (remaining > 0) {
                            target.write(chunk, 0, minOf(read, remaining))
                        }
                        if (read > remaining) {
                            truncated.set(true)
                            if (destroyOnCap) {
                                process.destroyForcibly()
                                break
                            }
                        }
                    }
                } catch (_: Exception) {
                }
            }, name).apply {
                isDaemon = true
                start()
            }

        val outThread = readerThread(process.inputStream, stdoutBuf, maxOutputBytes.coerceAtLeast(1_024), "shizuku-stdout")
        val errThread = readerThread(process.errorStream, stderrBuf, stderrCap, "shizuku-stderr")

        return try {
            val finished = process.waitFor(timeoutMillis.coerceAtLeast(1_000L), TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                outThread.join(1_000)
                errThread.join(1_000)
                arrayOf("-1", stdoutBuf.toString("UTF-8"), stderrBuf.toString("UTF-8"), "0")
            } else {
                outThread.join(2_000)
                errThread.join(2_000)
                arrayOf(
                    process.exitValue().toString(),
                    stdoutBuf.toString("UTF-8"),
                    stderrBuf.toString("UTF-8"),
                    if (truncated.get()) "1" else "0",
                )
            }
        } catch (_: Exception) {
            process.destroyForcibly()
            arrayOf("-1", stdoutBuf.toString("UTF-8"), stderrBuf.toString("UTF-8"), "0")
        } finally {
            activeProcess.compareAndSet(process, null)
            runCatching { process.inputStream.close() }
            runCatching { process.errorStream.close() }
            runCatching { process.outputStream.close() }
        }
    }

    override fun cancelRunning() {
        activeProcess.getAndSet(null)?.destroyForcibly()
    }

    override fun destroy() {
        cancelRunning()
        exitProcess(0)
    }
}
