package app.aether

import android.os.Build
import android.os.Bundle
import android.provider.Settings as SystemSettings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import android.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import app.aether.ui.AetherRoot
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var updateCheck: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val container = (application as AetherApp).container
        container.playback.connect()
        // The boot film plays on a cold start only: not when the activity is recreated.
        // Zephyr opens straight onto the room: there is no film to wait through.
        val coldStart = false
        booted = true
        val systemReducesMotion = SystemSettings.Global.getFloat(contentResolver, SystemSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        // Debug builds only: `--es aether.preview welcome` shows the welcome again without touching
        // the listener's settings, so it can be looked at on a phone that has been through it;
        // `--es aether.preview update` looks for an update as if this were an old version.
        val debug = packageName.endsWith(".debug")
        val preview = intent?.getStringExtra("aether.preview")
        val previewWelcome = debug && preview == "welcome"
        if (debug && preview == "update") container.updates.checkNow(pretend = "0.0.1")
        if (debug && preview == "morph") previewMorph()
        if (debug) listeningCheck(intent)
        // From the home-screen widget: the app opens on Now Playing.
        if (intent?.getBooleanExtra(EXTRA_NOW_PLAYING, false) == true) NowPlayingAsked.value = true
        setContent { AetherRoot(container, playBoot = coldStart, systemReducesMotion = systemReducesMotion, previewWelcome = previewWelcome) }
        // Full screen (PODIUM's D-85): Android's bars hidden while the setting is on; a swipe from the
        // edge shows them for a moment. The pages keep the room the bars take, so nothing moves under
        // the camera or jumps when they come and go.
        lifecycleScope.launch { container.settings.fullScreen.collect(::applyFullScreen) }
        lifecycleScope.launch { container.settings.lightTheme.collect(::applySystemBarAppearance) }
        lifecycleScope.launch {
            kotlinx.coroutines.flow.combine(container.settings.lock60, Smoothness.level) { lock, level -> lock || level >= 1 }
                .collect(::applyFrameRate)
        }
        lifecycleScope.launch { container.settings.autoSmooth.collect(::applyAutoSmooth) }
        lifecycleScope.launch { container.settings.perfMeter.collect(::applyPerfMeter) }
        // Every screen paints its own black from its first frame; the window's black beneath it was
        // one more full screen of paint on every frame. It stays for the splash, then goes.
        window.decorView.post { window.setBackgroundDrawable(null) }
    }

    // Some phones bring the bars back when the window has its focus again (a dialog, the shade): hidden again.
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyFullScreen((application as AetherApp).container.settings.fullScreen.value)
    }

    private fun applySystemBarAppearance(light: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = light
        controller.isAppearanceLightNavigationBars = light
    }

    private fun applyFullScreen(on: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        val bars = WindowInsetsCompat.Type.systemBars()
        if (on) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(bars)
        } else {
            controller.show(bars)
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_NOW_PLAYING, false)) NowPlayingAsked.value = true
        // Debug builds: the update preview works on a running app too.
        if (packageName.endsWith(".debug") && intent.getStringExtra("aether.preview") == "update") {
            (application as AetherApp).container.updates.checkNow(pretend = "0.0.1")
        }
        if (packageName.endsWith(".debug") && intent.getStringExtra("aether.preview") == "morph") {
            setIntent(intent)
            previewMorph()
        }
        // Debug builds: playlist sync checked live against the signed-in account (src/debug/SyncCheck.kt).
        if (packageName.endsWith(".debug")) SyncCheck.handle(intent, (application as AetherApp).container, this)
        // Debug builds: Now Playing's light changed to other colours, as a new song would change it, and back to the cover's own the next time, with no song changed.
        if (packageName.endsWith(".debug") && intent.getStringExtra("aether.preview") == "light") {
            app.aether.ui.player.AmbientPreview.turn.intValue++
        }
        // Debug builds: the wave the screen makes as the music goes out to a TV, with no TV.
        if (packageName.endsWith(".debug") && intent.getStringExtra("aether.preview") == "handoff") {
            app.aether.player.cast.CastController.previewHandoff()
        }
        if (packageName.endsWith(".debug")) listeningCheck(intent)
    }

    /**
     * Debug builds: playback set up for a listening check from adb, on the running app. `--es aether.repeat
     * off|all|one`, `--el aether.seek <ms>` (counted from the song's end when negative), `--es aether.play
     * on|off`, applied in that order.
     */
    private fun listeningCheck(intent: android.content.Intent?) {
        if (intent == null) return
        val playback = (application as AetherApp).container.playback
        intent.getStringExtra("aether.repeat")?.let { want ->
            playback.setRepeat(
                when (want) {
                    "one" -> app.aether.core.model.RepeatMode.ONE
                    "all" -> app.aether.core.model.RepeatMode.ALL
                    else -> app.aether.core.model.RepeatMode.OFF
                },
            )
        }
        if (intent.hasExtra("aether.seek")) {
            val at = intent.getLongExtra("aether.seek", 0L)
            val duration = playback.state.value.durationMs
            playback.seekTo(if (at < 0 && duration > 0) (duration + at).coerceAtLeast(0) else at.coerceAtLeast(0))
        }
        when (intent.getStringExtra("aether.play")) {
            "on" -> if (!playback.state.value.isPlaying) playback.toggle()
            "off" -> if (playback.state.value.isPlaying) playback.toggle()
        }
    }

    /** Debug builds: Automix's change of cover from the playing song to the next, over ten seconds. */
    private fun previewMorph() {
        val state = (application as AetherApp).container.playback.state.value
        val from = state.current ?: return
        val to = state.queue.getOrNull(state.index + 1) ?: return
        app.aether.player.AutomixState.preview(lifecycleScope, from.id.value, to.id.value, 10f)
    }

    override fun onStart() {
        super.onStart()
        // A quiet look for a newer AETHER, once the opening has played and the room has settled.
        val updates = (application as AetherApp).container.updates
        updateCheck?.cancel()
        updateCheck = lifecycleScope.launch {
            delay(UpdateCheckAfterMs)
            updates.autoCheck()
        }
    }

    override fun onResume() {
        super.onResume()
        // Back from Android's page that lets AETHER install updates: carry on with the one waiting.
        (application as AetherApp).container.updates.resumed()
    }

    override fun onStop() {
        updateCheck?.cancel()
        super.onStop()
    }

    override fun onDestroy() {
        stopPerfMeter()
        stopGovernor()
        super.onDestroy()
    }

    private var governorThread: android.os.HandlerThread? = null
    private var governorListener: android.view.Window.OnFrameMetricsAvailableListener? = null

    private fun stopGovernor() {
        governorListener?.let { window.removeOnFrameMetricsAvailableListener(it) }
        governorListener = null
        governorThread?.quitSafely()
        governorThread = null
    }

    /**
     * Auto smooth. Once the opening has settled (six seconds), the frames are counted in windows of a
     * second and a half. When 30 in 100 of a window's frames miss the 60 frames a second mark, for two
     * windows running, the app softens itself one step (see Smoothness). Counting against 60 even on a
     * 90 Hz screen, so a steady 60 is not taken for trouble. A still screen draws no frames and counts for nothing.
     */
    private fun applyAutoSmooth(on: Boolean) {
        stopGovernor()
        if (!on) {
            Smoothness.reset()
            return
        }
        val thread = android.os.HandlerThread("auto-smooth").also { it.start() }
        val warmUntil = System.nanoTime() + 6_000_000_000L
        var frames = 0
        var late = 0
        var bad = 0
        var since = System.nanoTime()
        val listener = android.view.Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            val now = System.nanoTime()
            if (now < warmUntil) {
                since = now
            } else {
                frames++
                if (metrics.getMetric(android.view.FrameMetrics.TOTAL_DURATION) > 16_700_000L) late++
                if (now - since >= 1_500_000_000L) {
                    bad = if (frames >= 20 && late * 100 / frames >= 30) bad + 1 else 0
                    if (bad >= 2 && Smoothness.stepDown()) {
                        bad = 0
                        runOnUiThread {
                            android.widget.Toast.makeText(this, "Smoother mode on", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                    frames = 0
                    late = 0
                    since = now
                }
            }
        }
        window.addOnFrameMetricsAvailableListener(listener, android.os.Handler(thread.looper))
        governorThread = thread
        governorListener = listener
    }

    private var meterView: android.widget.TextView? = null
    private var meterThread: android.os.HandlerThread? = null
    private var meterListener: android.view.Window.OnFrameMetricsAvailableListener? = null

    /** The screen held to 60 frames a second, or left to the phone's own choice. */
    private fun applyFrameRate(lock: Boolean) {
        val attrs = window.attributes
        attrs.preferredRefreshRate = if (lock) 60f else 0f
        window.attributes = attrs
    }

    private fun stopPerfMeter() {
        meterListener?.let { window.removeOnFrameMetricsAvailableListener(it) }
        meterListener = null
        meterThread?.quitSafely()
        meterThread = null
        meterView?.let { (it.parent as? android.view.ViewGroup)?.removeView(it) }
        meterView = null
    }

    /**
     * A small box in the corner: frames a second, the share that came later than the screen's refresh
     * allows, and the average milliseconds a frame took in all, on the app's own thread (ui) and on the
     * graphics chip (gpu, with the worst frame). Scroll or move things while reading it: a still screen
     * draws no frames.
     */
    private fun applyPerfMeter(on: Boolean) {
        stopPerfMeter()
        if (!on) return
        val dp = resources.displayMetrics.density
        val view = android.widget.TextView(this).apply {
            setTextColor(Color.WHITE)
            setBackgroundColor(0xB0000000.toInt())
            typeface = android.graphics.Typeface.MONOSPACE
            textSize = 10f
            setPadding((8 * dp).toInt(), (4 * dp).toInt(), (8 * dp).toInt(), (4 * dp).toInt())
            text = getString(R.string.perf_meter_label)
        }
        val place = android.widget.FrameLayout.LayoutParams(
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
            android.view.Gravity.TOP or android.view.Gravity.END,
        )
        place.topMargin = (48 * dp).toInt()
        place.rightMargin = (8 * dp).toInt()
        addContentView(view, place)
        val thread = android.os.HandlerThread("frame-meter").also { it.start() }
        var frames = 0
        var late = 0
        var total = 0L
        var ui = 0L
        var gpu = 0L
        var gpuMax = 0L
        var since = System.nanoTime()
        val listener = android.view.Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            val t = metrics.getMetric(android.view.FrameMetrics.TOTAL_DURATION)
            val g = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                metrics.getMetric(android.view.FrameMetrics.GPU_DURATION)
            } else {
                0L
            }
            frames++
            total += t
            gpu += g
            if (g > gpuMax) gpuMax = g
            ui += metrics.getMetric(android.view.FrameMetrics.INPUT_HANDLING_DURATION) +
                metrics.getMetric(android.view.FrameMetrics.ANIMATION_DURATION) +
                metrics.getMetric(android.view.FrameMetrics.LAYOUT_MEASURE_DURATION) +
                metrics.getMetric(android.view.FrameMetrics.DRAW_DURATION)
            @Suppress("DEPRECATION")
            val hz = windowManager.defaultDisplay?.refreshRate ?: 60f
            if (t > 1_000_000_000.0 / hz) late++
            val now = System.nanoTime()
            if (now - since >= 1_000_000_000L) {
                fun ms(sum: Long) = String.format(java.util.Locale.US, "%.1f", sum / frames / 1e6)
                val worst = String.format(java.util.Locale.US, "%.0f", gpuMax / 1e6)
                val text = "${hz.toInt()} Hz   $frames fps   late ${late * 100 / frames}%\n" +
                    "total ${ms(total)}  ui ${ms(ui)}  gpu ${ms(gpu)} (max $worst) ms  mode ${Smoothness.level.value}"
                view.post { view.text = text }
                frames = 0
                late = 0
                total = 0L
                ui = 0L
                gpu = 0L
                gpuMax = 0L
                since = now
            }
        }
        window.addOnFrameMetricsAvailableListener(listener, android.os.Handler(thread.looper))
        meterView = view
        meterThread = thread
        meterListener = listener
    }

    companion object {
        /** An intent's ask to open on Now Playing (the home-screen widget's). */
        const val EXTRA_NOW_PLAYING = "aether.nowplaying"

        /** Asked to open on Now Playing, and not yet: the Shell opens it once there's a song to show. */
        val NowPlayingAsked = kotlinx.coroutines.flow.MutableStateFlow(false)

        /** Per process: coming back to a running app never replays the boot. */
        private var booted = false

        /** Long enough for the boot film and the first room to have the screen to themselves. */
        private const val UpdateCheckAfterMs = 6_000L
    }
}
