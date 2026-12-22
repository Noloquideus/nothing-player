package dev.noloquideus.nothingplayer.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext


const val UpdateScanSweepMs = 1_100


sealed interface UpdateTilePhase {
    data object Idle : UpdateTilePhase
    data object Checking : UpdateTilePhase
    data class Available(val version: String) : UpdateTilePhase
    data class Downloading(val version: String, val percent: Int) : UpdateTilePhase
    data class Verifying(val version: String) : UpdateTilePhase
    data class Ready(val version: String) : UpdateTilePhase
    data object UpToDate : UpdateTilePhase
    data object Offline : UpdateTilePhase
    data class Failed(val version: String?) : UpdateTilePhase
}


object AppUpdateController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(2, TimeUnit.MINUTES)
        .retryOnConnectionFailure(true)
        .build()
    private val _phase = MutableStateFlow<UpdateTilePhase>(UpdateTilePhase.Idle)
    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    private var offer: UpdateLookup.Available? = null
    private var packageFile: File? = null

    val phase: StateFlow<UpdateTilePhase> = _phase

    fun onClick(context: Context) {
        when (val current = _phase.value) {
            UpdateTilePhase.Idle, UpdateTilePhase.UpToDate, UpdateTilePhase.Offline, is UpdateTilePhase.Failed -> check(context)
            is UpdateTilePhase.Available -> download(context, current.version)
            is UpdateTilePhase.Ready -> install(context)
            else -> Unit
        }
    }

    fun onInstallStatus(status: Int) {
        val version = offer?.version
        _phase.value = when (status) {
            PackageInstaller.STATUS_SUCCESS -> {
                showUpToDate()
                return
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> version?.let { UpdateTilePhase.Available(it) } ?: UpdateTilePhase.Idle
            PackageInstaller.STATUS_PENDING_USER_ACTION -> version?.let { UpdateTilePhase.Ready(it) } ?: UpdateTilePhase.Idle
            else -> UpdateTilePhase.Failed(version)
        }
    }

    private fun check(context: Context) {
        if (downloadJob?.isActive == true) return
        checkJob?.cancel()
        _phase.value = UpdateTilePhase.Checking
        val startedAt = SystemClock.elapsedRealtime()
        checkJob = scope.launch {
            val result = GitHubUpdateChecker.lookup()
            awaitScanCycle(startedAt)
            when (result) {
                is UpdateLookup.Available -> {
                    offer = result
                    _phase.value = UpdateTilePhase.Available(result.version)
                }
                UpdateLookup.Current -> showUpToDate()
                UpdateLookup.Offline -> _phase.value = UpdateTilePhase.Offline
            }
        }
    }

    private fun showUpToDate() {
        _phase.value = UpdateTilePhase.UpToDate
        checkJob = scope.launch {
            delay(1_600)
            if (_phase.value == UpdateTilePhase.UpToDate) _phase.value = UpdateTilePhase.Idle
        }
    }

    private suspend fun awaitScanCycle(startedAt: Long) {
        val cycle = UpdateScanSweepMs * 2L
        val remainder = (SystemClock.elapsedRealtime() - startedAt) % cycle
        if (remainder != 0L) delay(cycle - remainder)
    }

    private fun download(context: Context, version: String) {
        val current = offer ?: return
        if (current.version != version || downloadJob?.isActive == true) return
        val app = context.applicationContext
        val target = File(app.cacheDir, "nothing-player-update.apk")
        downloadJob = scope.launch {
            _phase.value = UpdateTilePhase.Downloading(version, 0)
            val saved = runCatching {
                withContext(Dispatchers.IO) {
                    downloadFile(current.url, target) { percent ->
                        _phase.value = UpdateTilePhase.Downloading(version, percent)
                    }
                    _phase.value = UpdateTilePhase.Verifying(version)
                    verify(app, target, current.digest)
                    target
                }
            }
            saved.onSuccess { file ->
                packageFile = file
                _phase.value = UpdateTilePhase.Ready(version)
                install(context)
            }.onFailure {
                target.delete()
                packageFile = null
                _phase.value = UpdateTilePhase.Failed(version)
            }
        }
    }

    private fun install(context: Context) {
        val app = context.applicationContext
        val file = packageFile ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !app.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return
        }
        runCatching {
            val installer = app.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setAppPackageName(app.packageName)
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                session.openWrite("base.apk", 0, file.length()).use { output ->
                    file.inputStream().use { input -> input.copyTo(output) }
                    session.fsync(output)
                }
                val intent = Intent(app, UpdateInstallReceiver::class.java)
                val pending = PendingIntent.getBroadcast(
                    app,
                    sessionId,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                session.commit(pending.intentSender)
            }
        }.onFailure {
            _phase.value = UpdateTilePhase.Failed(offer?.version)
        }
    }

    private suspend fun downloadFile(url: String, target: File, onProgress: (Int) -> Unit) {
        val request = Request.Builder().url(url).header("Accept", "application/octet-stream").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Update server returned HTTP ${response.code}")
            val body = response.body ?: error("Update package was empty")
            val total = body.contentLength()
            target.parentFile?.mkdirs()
            target.outputStream().use { output ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var readTotal = 0L
                    var reported = -1
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        readTotal += read
                        val percent = if (total > 0L) ((readTotal * 100L) / total).toInt().coerceIn(0, 100) else 0
                        if (percent != reported) {
                            reported = percent
                            onProgress(percent)
                        }
                    }
                }
            }
        }
        if (!target.isFile || target.length() <= 0L) error("Update package was empty")
        onProgress(100)
    }

    private fun verify(context: Context, file: File, digest: String?) {
        val expected = digest?.substringAfter("sha256:", "")?.lowercase()?.takeIf { it.isNotBlank() && !it.contains(':') }
        if (expected != null) {
            val actual = sha256(file)
            if (!actual.equals(expected, ignoreCase = true)) error("Checksum does not match")
        }
        val archive = context.packageManager.getPackageArchiveInfo(file.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
            ?: error("Package is unreadable")
        if (archive.packageName != context.packageName) error("Package does not match")
        val installed = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        if (!sameSigners(signers(archive), signers(installed))) error("Signature does not match")
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun signers(info: PackageInfo): List<ByteArray> {
        return info.signingInfo?.apkContentsSigners?.map { it.toByteArray() }.orEmpty()
    }

    private fun sameSigners(left: List<ByteArray>, right: List<ByteArray>): Boolean {
        if (left.isEmpty() || left.size != right.size) return false
        return left.all { item -> right.any { other -> item.contentEquals(other) } }
    }
}
