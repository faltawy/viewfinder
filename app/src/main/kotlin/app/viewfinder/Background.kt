package app.viewfinder

import android.Manifest
import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.launch

/** What the app has to keep doing when nobody is looking at it. */
data class Work(
    /** Files finished and in total since the queue was last empty; a total of 0 means nothing is being saved. */
    val done: Int = 0,
    val total: Int = 0,
    /** 0..1 over the whole batch, counting part-saved files. */
    val fraction: Float = 0f,
    /** Connected and saving each new shot as it's taken. */
    val autoSave: Boolean = false,
    /** Connected and noting where each new shot is taken. */
    val locating: Boolean = false,
) {
    val saving: Boolean get() = total > 0
    val watching: Boolean get() = autoSave || locating

    val title: String get() = when {
        saving && total == 1 -> "Saving 1 file"
        saving -> "Saving ${minOf(done + 1, total)} of $total files"
        autoSave -> "Saving new shots as you take them"
        else -> "Adding location to new shots"
    }
}

/** The work [this] state calls for in the background, or null when Android may let the app rest. */
val UiState.work: Work? get() {
    val connected = connection is Connection.Connected
    val total = if (busyCount == 0) 0 else batchDone + batchFailed + busyCount
    val done = if (total == 0) 0 else batchDone + batchFailed
    return Work(
        done = done,
        total = total,
        fraction = if (total == 0) 0f else (done + saving.values.sum()) / total,
        autoSave = connected && autoSave,
        locating = connected && tagLocation,
    ).takeIf { it.saving || it.watching }
}

/** How a batch ended, for someone who wasn't watching. */
fun batchResult(saved: Int, failed: Int): String {
    fun files(n: Int) = if (n == 1) "1 file" else "$n files"
    return when {
        failed == 0 -> "Saved ${files(saved)}"
        saved == 0 -> "Couldn't save ${files(failed)}"
        else -> "Saved ${files(saved)}, couldn't save $failed"
    }
}

/** Links the view model, which does the work, with [CameraService], which keeps Android from stopping it. */
object Background {
    val work = MutableStateFlow<Work?>(null)

    /** Presses of the notification's Stop button. */
    val stops = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    /** True while the app is on screen. */
    var visible = false
        private set

    internal var running = false

    fun update(context: Context, now: Work?) {
        work.value = now
        ensureRunning(context)
    }

    fun shown(context: Context) {
        visible = true
        context.getSystemService(NotificationManager::class.java).cancel(RESULT_ID)
        ensureRunning(context)
    }

    fun hidden() {
        visible = false
    }

    private fun ensureRunning(context: Context) {
        if (work.value == null || running) return
        try {
            context.startForegroundService(Intent(context, CameraService::class.java))
            running = true
        } catch (e: ForegroundServiceStartNotAllowedException) {
            // Work that began with the app already in the background; tried again when it's next opened.
            Log.d("Viewfinder", "can't keep running in the background: ${e.message}")
        }
    }

    /** Tells someone who left the app how things ended. */
    fun report(context: Context, title: String, text: String? = null) {
        if (visible) return
        val manager = context.getSystemService(NotificationManager::class.java)
        createChannels(context)
        manager.notify(
            RESULT_ID,
            NotificationCompat.Builder(context, RESULTS)
                .setSmallIcon(R.drawable.ic_tile_remote)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .setContentIntent(openApp(context))
                .build(),
        )
    }

    internal fun createChannels(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannels(
            listOf(
                NotificationChannel(ONGOING, "Saving in the background", NotificationManager.IMPORTANCE_LOW),
                NotificationChannel(RESULTS, "Finished and interrupted saves", NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )
    }

    internal fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE,
    )

    internal const val ONGOING = "ongoing"
    private const val RESULTS = "results"
    internal const val ONGOING_ID = 1
    private const val RESULT_ID = 2
}

/**
 * Keeps the app running while [Background.work] has something to do, and shows it as a notification. It does none
 * of the work itself. Swiping the app away from the recent apps ends it, since that closes the camera link too.
 */
class CameraService : Service() {
    private val scope = CoroutineScope(Dispatchers.Main.immediate)
    private var updates: Job? = null
    private var types = 0
    private lateinit var wakeLock: PowerManager.WakeLock

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Background.createChannels(this)
        // The screen going off must not pause a transfer, or the camera drops the connection.
        wakeLock = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "viewfinder:camera")
        wakeLock.acquire(MAX_AWAKE_MS)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Background.stops.tryEmit(Unit)
            return START_NOT_STICKY
        }
        // Android requires this for every start, even if the work finished in the meantime.
        show(Background.work.value ?: Work())
        if (updates?.isActive != true) {
            updates = scope.launch {
                Background.work.takeWhile { it != null }.filterNotNull().collect {
                    show(it)
                    delay(UPDATE_MS) // Android drops notification updates that come faster
                }
                Background.running = false
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        if (wakeLock.isHeld) wakeLock.release()
        super.onDestroy()
    }

    private fun show(work: Work) {
        val precise = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val wanted = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or
            if (work.locating && precise) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        val notification = notification(work)
        if (wanted == types) {
            getSystemService(NotificationManager::class.java).notify(Background.ONGOING_ID, notification)
            return
        }
        try {
            ServiceCompat.startForeground(this, Background.ONGOING_ID, notification, wanted)
        } catch (e: SecurityException) {
            // Location can only be added while the app is on screen; saving goes on without it.
            Log.d("Viewfinder", "no location in the background: ${e.message}")
            ServiceCompat.startForeground(this, Background.ONGOING_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        }
        types = wanted
    }

    private fun notification(work: Work): Notification {
        val stop = PendingIntent.getService(
            this, 0, Intent(this, CameraService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, Background.ONGOING)
            .setSmallIcon(R.drawable.ic_tile_remote)
            .setContentTitle(work.title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(if (work.saving) NotificationCompat.CATEGORY_PROGRESS else NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(Background.openApp(this))
            .apply { if (work.saving) setProgress(100, (work.fraction * 100).toInt(), false) }
            .addAction(0, if (work.saving) "Stop saving" else "Disconnect", stop)
            .build()
    }

    private companion object {
        const val ACTION_STOP = "app.viewfinder.action.STOP"
        const val UPDATE_MS = 500L
        const val MAX_AWAKE_MS = 6 * 60 * 60 * 1000L
    }
}
