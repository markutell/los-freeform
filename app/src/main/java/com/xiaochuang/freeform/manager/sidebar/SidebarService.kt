package com.xiaochuang.freeform.manager.sidebar

import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.*
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.xiaochuang.freeform.common.model.AppInfo
import com.xiaochuang.freeform.manager.core.domain.repository.IReyamfRepository
import com.xiaochuang.freeform.manager.services.YAMFManagerProxy
import com.xiaochuang.freeform.xposed.IAppListCallback
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.flow.first

@AndroidEntryPoint
class SidebarService : LifecycleService() {
    companion object {
        const val ACTION_APPLY_SETTINGS =
            "com.xiaochuang.freeform.action.APPLY_SIDEBAR_SETTINGS"
    }

    @Inject lateinit var repository: IReyamfRepository

    private lateinit var wm: WindowManager
    private lateinit var root: LinearLayout
    private lateinit var handle: View
    private lateinit var panel: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var header: LinearLayout

    private var attached = false
    private var expanded = false
    private var settingsMode = false
    private var choosingApp = false

    private val prefs by lazy {
        getSharedPreferences("sidebar_settings", MODE_PRIVATE)
    }

    private val rightSide get() = prefs.getBoolean("right_side", false)
    private val autoHide get() = prefs.getBoolean("auto_hide", true)
    private val handleHeight get() = prefs.getInt("handle_height", 64)
    private val handleWidth get() = prefs.getInt("visible_width", prefs.getInt("handle_width", 5))
    private val touchWidth get() = prefs.getInt("touch_width", 40)
    private val panelWidth get() = prefs.getInt("panel_width", 230)
    private val edgeOffset get() = prefs.getInt("edge_offset", 16)
    private val verticalPosition get() = prefs.getInt("vertical_position", 50)
    private val handleOpacity get() = prefs.getInt("handle_opacity", 86)
    private val opacity get() = prefs.getInt("panel_opacity", 92)

    private val params by lazy {
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = (if (rightSide) Gravity.END else Gravity.START) or Gravity.CENTER_VERTICAL
        }
    }

    private fun dp(v: Int) =
        (v * resources.displayMetrics.density).toInt()

    private fun bg(color: Int, radius: Int = 12) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun ensureForeground() {
        val channelId = "los_freeform_sidebar"

        if (android.os.Build.VERSION.SDK_INT >= 26) {
            val channel = android.app.NotificationChannel(
                channelId,
                "LOSFreeform Sidebar",
                android.app.NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(android.app.NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        val builder = if (android.os.Build.VERSION.SDK_INT >= 26) {
            android.app.Notification.Builder(this, channelId)
        } else {
            android.app.Notification.Builder(this)
        }

        val notification = builder
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("LOSFreeform")
            .setContentText("Sidebar sedang aktif")
            .setOngoing(true)
            .build()

        startForeground(1001, notification)
    }

    override fun onCreate() {
        super.onCreate()
        ensureForeground()

        if (!android.provider.Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Izinkan Display over other apps", Toast.LENGTH_LONG).show()
            stopSelf()
            return
        }

        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        buildSidebar()
        loadFavorites()
    }

    private fun buildSidebar() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        handle = View(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            setOnTouchListener(DragListener())
        }

        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = bg(Color.argb(opacity * 255 / 100, 30, 30, 38), 18)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            visibility = View.GONE
        }

        header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        root.addView(handle)
        root.addView(
            panel,
            LinearLayout.LayoutParams(dp(panelWidth), dp(390)).apply {
                marginStart = dp(7)
            }
        )

        panel.addView(header)
        panel.addView(
            content,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )

        try {
            wm.addView(root, params)
            attached = true
            updateHandle()
            updateSide()
        } catch (e: Exception) {
            Toast.makeText(this, "Sidebar: ${e.message}", Toast.LENGTH_LONG).show()
            stopSelf()
        }
    }

    private fun updateHandle() {
        handle.layoutParams = LinearLayout.LayoutParams(
            dp(touchWidth),
            dp(handleHeight)
        )

        val empty = (touchWidth - handleWidth).coerceAtLeast(0)
        val left = if (rightSide) empty else 0
        val right = if (rightSide) 0 else empty

        handle.background = android.graphics.drawable.InsetDrawable(
            bg(Color.WHITE, 8), dp(left), 0, dp(right), 0
        )
        handle.alpha = handleOpacity / 100f
    }

    private fun updateSide() {
        root.removeAllViews()

        val panelParams = LinearLayout.LayoutParams(dp(panelWidth), dp(390))
            .apply { marginStart = dp(7) }

        if (rightSide) {
            root.addView(panel, panelParams)
            root.addView(handle)
            params.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        } else {
            root.addView(handle)
            root.addView(panel, panelParams)
            params.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        }

        params.x = dp(edgeOffset)
        val screenHeight = resources.displayMetrics.heightPixels
        params.y = ((verticalPosition - 50) / 100f * screenHeight).toInt()

        if (attached) {
            try {
                wm.updateViewLayout(root, params)
            } catch (_: Exception) {}
        }
    }

    private fun togglePanel() {
        expanded = !expanded
        panel.visibility = if (expanded) View.VISIBLE else View.GONE
        if (expanded) {
            settingsMode = false
            choosingApp = false
            loadFavorites()
        }
    }

    private fun button(text: String, action: () -> Unit): TextView =
        TextView(this).apply {
            this.text = text
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setPadding(dp(10), dp(5), dp(10), dp(5))
            setOnClickListener { action() }
        }

    private fun makeHeader(title: String) {
        header.removeAllViews()

        header.addView(
            TextView(this).apply {
                text = title
                textSize = 16f
                setTextColor(Color.WHITE)
                setTypeface(null, android.graphics.Typeface.BOLD)
            },
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        header.addView(button("＋") {
            showAppPicker()
        })

        header.addView(button("⚙") {
            showSettings()
        })
    }

    private fun loadFavorites() {
        if (!::content.isInitialized) return

        lifecycleScope.launch {
            try {
                val apps = withContext(Dispatchers.IO) {
                    repository.getAppInfoList().first()
                }
                showFavorites(apps)
            } catch (e: Exception) {
                Toast.makeText(
                    this@SidebarService,
                    "Gagal membaca favorit: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun showFavorites(apps: List<AppInfo>) {
        settingsMode = false
        choosingApp = false
        makeHeader("Favorites")
        content.removeAllViews()

        if (apps.isEmpty()) {
            content.addView(TextView(this).apply {
                text = "Belum ada aplikasi.\nTekan + untuk menambahkan."
                textSize = 13f
                setTextColor(Color.LTGRAY)
                setPadding(dp(5), dp(15), dp(5), dp(15))
            })
        }

        apps.forEach { app ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(5), dp(8), dp(5), dp(8))
            }

            val icon = ImageView(this).apply {
                try {
                    setImageDrawable(app.activityInfo.loadIcon(packageManager))
                } catch (_: Exception) {}
            }

            val label = TextView(this).apply {
                text = try {
                    app.activityInfo.loadLabel(packageManager).toString()
                } catch (_: Exception) {
                    "Application"
                }
                textSize = 13f
                maxLines = 1
                setTextColor(Color.WHITE)
                setPadding(dp(9), 0, 0, 0)
            }

            row.addView(icon, LinearLayout.LayoutParams(dp(34), dp(34)))
            row.addView(label, LinearLayout.LayoutParams(0, -2, 1f))

            row.addView(button("×") {
                lifecycleScope.launch(Dispatchers.IO) {
                    repository.deleteAppInfo(app)
                    delay(150)
                    withContext(Dispatchers.Main) {
                        loadFavorites()
                    }
                }
            })

            row.setOnClickListener {
                try {
                    YAMFManagerProxy.createWindowUserspace(app)
                    if (autoHide) togglePanel()
                } catch (e: Exception) {
                    Toast.makeText(this, "Gagal membuka aplikasi", Toast.LENGTH_SHORT).show()
                }
            }

            content.addView(row)
        }
    }

    private fun showAppPicker() {
        choosingApp = true
        settingsMode = false
        makeHeader("Tambah aplikasi")
        content.removeAllViews()

        val progress = TextView(this).apply {
            text = "Memuat aplikasi..."
            setTextColor(Color.WHITE)
            setPadding(dp(5), dp(12), dp(5), dp(12))
        }
        content.addView(progress)

        val receivedApps = linkedMapOf<String, AppInfo>()

        YAMFManagerProxy.getAppListAsync(object : IAppListCallback.Stub() {

            override fun onAppListReceived(appList: MutableList<AppInfo>) {
                synchronized(receivedApps) {
                    appList.forEach { app ->
                        val key = "${app.activityInfo.packageName}:${app.activityInfo.name}:${app.userId}"
                        receivedApps[key] = app
                    }
                }
            }

            override fun onAppListFinished() {
                lifecycleScope.launch(Dispatchers.Main) {
                    if (!choosingApp) return@launch

                    val apps = synchronized(receivedApps) {
                        receivedApps.values.toList()
                    }

                    content.removeAllViews()

                    if (apps.isEmpty()) {
                        progress.text = "Tidak ada aplikasi yang diterima."
                        content.addView(progress)
                        return@launch
                    }

                    val scroll = ScrollView(this@SidebarService)
                    val list = LinearLayout(this@SidebarService).apply {
                        orientation = LinearLayout.VERTICAL
                    }

                    apps.sortedBy {
                        try {
                            it.activityInfo.loadLabel(packageManager)
                                .toString().lowercase()
                        } catch (_: Exception) {
                            it.activityInfo.packageName.lowercase()
                        }
                    }.forEach { app ->

                        val row = TextView(this@SidebarService).apply {
                            text = try {
                                "＋  ${app.activityInfo.loadLabel(packageManager)}"
                            } catch (_: Exception) {
                                "＋  ${app.activityInfo.packageName}"
                            }
                            textSize = 13f
                            setTextColor(Color.WHITE)
                            setPadding(dp(7), dp(11), dp(7), dp(11))
                        }

                        row.setOnClickListener {
                            row.isEnabled = false

                            lifecycleScope.launch {
                                try {
                                    repository.insertAppInfo(app)

                                    delay(700)

                                    Toast.makeText(
                                        this@SidebarService,
                                        "Favorit ditambahkan",
                                        Toast.LENGTH_SHORT
                                    ).show()

                                    choosingApp = false
                                    loadFavorites()
                                } catch (e: Exception) {
                                    row.isEnabled = true
                                    Toast.makeText(
                                        this@SidebarService,
                                        "Gagal menambahkan: ${e.message}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        }

                        list.addView(row)
                    }

                    scroll.addView(list)
                    content.addView(scroll, LinearLayout.LayoutParams(-1, -1))
                }
            }
        })
    }

    private fun showSettings() {
        settingsMode = true
        choosingApp = false
        makeHeader("Sidebar Settings")
        content.removeAllViews()

        fun option(name: String, value: String, action: () -> Unit) {
            content.addView(TextView(this).apply {
                text = "$name\n$value"
                textSize = 13f
                setTextColor(Color.WHITE)
                setPadding(dp(7), dp(10), dp(7), dp(10))
                setOnClickListener { action() }
            })
        }

        option("Posisi", if (rightSide) "Kanan" else "Kiri") {
            prefs.edit().putBoolean("right_side", !rightSide).apply()
            updateSide()
            showSettings()
        }

        option("Panjang handle", "$handleHeight dp") {
            val next = when (handleHeight) {
                48 -> 64
                64 -> 80
                else -> 48
            }
            prefs.edit().putInt("handle_height", next).apply()
            updateHandle()
            showSettings()
        }

        option("Ketebalan handle", "$handleWidth dp") {
            val next = if (handleWidth == 5) 7 else if (handleWidth == 7) 9 else 5
            prefs.edit().putInt("handle_width", next).apply()
            updateHandle()
            showSettings()
        }

        option("Lebar panel", "$panelWidth dp") {
            val next = when (panelWidth) {
                190 -> 230
                230 -> 260
                else -> 190
            }
            prefs.edit().putInt("panel_width", next).apply()
            updateSide()
            showSettings()
        }

        option("Transparansi", "${opacity * 100 / 255}%") {
            val next = when (opacity) {
                180 -> 215
                215 -> 245
                else -> 180
            }
            prefs.edit().putInt("opacity", next).apply()
            panel.background = bg(Color.argb(next, 30, 30, 38), 18)
            showSettings()
        }

        option("Auto hide", if (autoHide) "Aktif" else "Nonaktif") {
            prefs.edit().putBoolean("auto_hide", !autoHide).apply()
            showSettings()
        }

        content.addView(button("← Kembali") {
            settingsMode = false
            loadFavorites()
        })
    }

    private inner class DragListener : View.OnTouchListener {
        private var startX = 0f
        private var startY = 0f
        private var initialX = 0
        private var initialY = 0
        private var moved = false
        private var gestureTriggered = false
        private var gestureMode = "double_tap"

        private var lastTapTime = 0L
        private var lastTapX = 0f
        private var lastTapY = 0f

        private val touchHandler =
            android.os.Handler(android.os.Looper.getMainLooper())

        private val longPressAction = Runnable {
            if (!moved && gestureMode == "long_press") {
                gestureTriggered = true
                togglePanel()
            }
        }

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    startY = event.rawY
                    initialX = params.x
                    initialY = params.y

                    moved = false
                    gestureTriggered = false

                    gestureMode = prefs.getString(
                        "activation_gesture",
                        "double_tap"
                    ) ?: "double_tap"

                    touchHandler.removeCallbacks(longPressAction)

                    if (gestureMode == "long_press") {
                        touchHandler.postDelayed(longPressAction, 500L)
                    }

                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - startX).toInt()
                    val dy = (event.rawY - startY).toInt()

                    val threshold = dp(35)

                    // Swipe ke arah tengah layar.
                    if (gestureMode == "swipe" && !moved) {
                        val swipeInward =
                            if (rightSide) dx < -threshold
                            else dx > threshold

                        if (swipeInward) {
                            gestureTriggered = true
                            touchHandler.removeCallbacks(longPressAction)
                            togglePanel()
                            return true
                        }

                        // Gerakan horizontal menuju tengah belum dianggap drag.
                        val movingInward =
                            if (rightSide) dx < -dp(5)
                            else dx > dp(5)

                        if (movingInward && abs(dy) <= dp(5)) {
                            return true
                        }
                    }

                    if (abs(dx) > dp(5) || abs(dy) > dp(5)) {
                        moved = true
                        touchHandler.removeCallbacks(longPressAction)
                    }

                    // Gerakan selain swipe pemanggilan tetap bisa
                    // digunakan untuk memindahkan posisi handle.
                    if (moved && !gestureTriggered) {
                        params.x = initialX + if (rightSide) -dx else dx
                        params.y = initialY + dy

                        if (attached) {
                            try {
                                wm.updateViewLayout(root, params)
                            } catch (_: Exception) {}
                        }
                    }

                    return true
                }

                MotionEvent.ACTION_UP -> {
                    touchHandler.removeCallbacks(longPressAction)

                    if (!moved && !gestureTriggered &&
                        gestureMode == "double_tap"
                    ) {
                        val now = event.eventTime
                        val distance = kotlin.math.hypot(
                            (event.rawX - lastTapX).toDouble(),
                            (event.rawY - lastTapY).toDouble()
                        )

                        if (
                            lastTapTime > 0L &&
                            now - lastTapTime <= 350L &&
                            distance <= dp(40)
                        ) {
                            lastTapTime = 0L
                            togglePanel()
                        } else {
                            lastTapTime = now
                            lastTapX = event.rawX
                            lastTapY = event.rawY
                        }
                    }

                    return true
                }

                MotionEvent.ACTION_CANCEL -> {
                    touchHandler.removeCallbacks(longPressAction)
                    return true
                }
            }

            return true
        }
    }

    override fun onStartCommand(
        intent: android.content.Intent?,
        flags: Int,
        startId: Int
    ): Int {
        super.onStartCommand(intent, flags, startId)

        if (intent?.action == ACTION_APPLY_SETTINGS && attached) {
            updateHandle()
            panel.layoutParams = LinearLayout.LayoutParams(
                dp(panelWidth), dp(390)
            ).apply { marginStart = dp(7) }
            panel.background = bg(Color.argb(opacity * 255 / 100, 30, 30, 38), 18)
            updateSide()
        }

        return START_STICKY
    }

    override fun onDestroy() {
        if (attached) {
            try {
                wm.removeView(root)
            } catch (_: Exception) {}
            attached = false
        }
        super.onDestroy()
    }
}
