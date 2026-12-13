package com.xiaochuang.freeform.manager.sidebar

import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.xiaochuang.freeform.common.model.AppInfo
import com.xiaochuang.freeform.manager.core.domain.repository.IReyamfRepository
import com.xiaochuang.freeform.manager.services.YAMFManagerProxy
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.abs

@AndroidEntryPoint
class SidebarService : LifecycleService() {

    @Inject
    lateinit var repository: IReyamfRepository

    private lateinit var wm: WindowManager
    private lateinit var root: LinearLayout
    private lateinit var handle: TextView
    private lateinit var panel: LinearLayout

    private var attached = false
    private var expanded = false

    private val params by lazy {
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            x = 0
            y = 0
        }
    }

    override fun onBind(intent: android.content.Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onCreate() {
        super.onCreate()

        if (!android.provider.Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Overlay permission diperlukan", Toast.LENGTH_LONG).show()
            stopSelf()
            return
        }

        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        createSidebar()
        loadFavorites()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun background(color: Int, radius: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }

    private fun createSidebar() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        handle = TextView(this).apply {
            text = "❮"
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = background(Color.rgb(45, 45, 55), 12)
            setPadding(dp(10), dp(18), dp(10), dp(18))
            setOnClickListener { togglePanel() }
        }

        panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = background(Color.rgb(35, 35, 42), 18)
            setPadding(dp(10), dp(12), dp(10), dp(12))
            visibility = View.GONE
        }

        root.addView(handle)
        root.addView(
            panel,
            LinearLayout.LayoutParams(dp(190), dp(300)).apply {
                marginStart = dp(6)
            }
        )

        handle.setOnTouchListener(DragListener())

        try {
            wm.addView(root, params)
            attached = true
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal membuat sidebar: ${e.message}", Toast.LENGTH_LONG).show()
            stopSelf()
        }
    }

    private fun togglePanel() {
        expanded = !expanded
        panel.visibility = if (expanded) View.VISIBLE else View.GONE
        handle.text = if (expanded) "❯" else "❮"
    }

    private fun loadFavorites() {
        lifecycleScope.launch {
            try {
                val favorites = withContext(Dispatchers.IO) {
                    repository.getAppInfoList().let { flow ->
                        var result = emptyList<AppInfo>()
                        flow.collect { result = it }
                        result
                    }
                }
                showFavorites(favorites)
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
        panel.removeAllViews()

        val title = TextView(this).apply {
            text = "Favorite apps"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding(dp(4), dp(4), dp(4), dp(12))
        }
        panel.addView(title)

        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        if (apps.isEmpty()) {
            list.addView(TextView(this).apply {
                text = "Belum ada favorit.\nLong-press aplikasi di App List untuk menambah."
                textSize = 12f
                setTextColor(Color.LTGRAY)
                setPadding(dp(6), dp(12), dp(6), dp(12))
            })
        }

        apps.forEach { app ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(6), dp(9), dp(6), dp(9))
                background = background(Color.TRANSPARENT, 8)
            }

            val icon = TextView(this).apply {
                gravity = Gravity.CENTER
                text = "●"
                textSize = 20f
                setTextColor(Color.WHITE)
            }

            try {
                icon.background = app.activityInfo.loadIcon(packageManager)
                icon.text = ""
            } catch (_: Exception) {
                // Fallback icon
            }

            val label = TextView(this).apply {
                text = app.activityInfo.loadLabel(packageManager).toString()
                textSize = 13f
                setTextColor(Color.WHITE)
                maxLines = 1
                setPadding(dp(10), 0, 0, 0)
            }

            item.addView(icon, LinearLayout.LayoutParams(dp(32), dp(32)))
            item.addView(
                label,
                LinearLayout.LayoutParams(0, -2, 1f)
            )

            item.setOnClickListener {
                try {
                    YAMFManagerProxy.createWindowUserspace(app)
                    togglePanel()
                } catch (e: Exception) {
                    Toast.makeText(this, "Gagal membuka aplikasi", Toast.LENGTH_SHORT).show()
                }
            }

            item.setOnLongClickListener {
                lifecycleScope.launch(Dispatchers.IO) {
                    repository.deleteAppInfo(app)
                    loadFavorites()
                }
                Toast.makeText(this, "Favorit dihapus", Toast.LENGTH_SHORT).show()
                true
            }

            list.addView(item)
        }

        scroll.addView(list)
        panel.addView(
            scroll,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )
    }

    private inner class DragListener : View.OnTouchListener {
        private var startX = 0f
        private var startY = 0f
        private var initialX = 0
        private var initialY = 0
        private var moved = false

        override fun onTouch(view: View, event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX
                    startY = event.rawY
                    initialX = params.x
                    initialY = params.y
                    moved = false
                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - startX).toInt()
                    val dy = (event.rawY - startY).toInt()

                    if (abs(dx) > dp(5) || abs(dy) > dp(5)) moved = true

                    params.x = initialX + dx
                    params.y = initialY + dy

                    if (attached) {
                        try {
                            wm.updateViewLayout(root, params)
                        } catch (_: Exception) {}
                    }
                    return true
                }

                MotionEvent.ACTION_UP -> {
                    if (!moved) togglePanel()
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
