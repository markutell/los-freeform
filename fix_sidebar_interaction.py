from pathlib import Path
import re
import shutil

p = Path("app/src/main/java/com/xiaochuang/freeform/manager/sidebar/SidebarService.kt")
s = p.read_text()

backup = str(p) + ".before-longpress-picker"
shutil.copy2(p, backup)

# ==================================================
# 1. GANTI APP PICKER: KUMPULKAN SEMUA BATCH APLIKASI
# ==================================================

start = s.find("    private fun showAppPicker() {")
end = s.find("    private fun showSettings()", start)

if start == -1 or end == -1:
    raise SystemExit("GAGAL: showAppPicker/showSettings tidak ditemukan.")

picker = r'''    private fun showAppPicker() {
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

'''
s = s[:start] + picker + s[end:]

# ==================================================
# 2. GANTI DRAG LISTENER: LONG PRESS UNTUK BUKA PANEL
# ==================================================

start = s.find("    private inner class DragListener : View.OnTouchListener {")
end = s.find("    override fun onStartCommand(", start)

if start == -1 or end == -1:
    raise SystemExit("GAGAL: DragListener/onStartCommand tidak ditemukan.")

listener = r'''    private inner class DragListener : View.OnTouchListener {
        private var startX = 0f
        private var startY = 0f
        private var initialX = 0
        private var initialY = 0
        private var moved = false
        private var longPressed = false

        private val touchHandler =
            android.os.Handler(android.os.Looper.getMainLooper())

        private val longPressAction = Runnable {
            if (!moved) {
                longPressed = true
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
                    longPressed = false

                    touchHandler.removeCallbacks(longPressAction)
                    touchHandler.postDelayed(longPressAction, 500L)
                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - startX).toInt()
                    val dy = (event.rawY - startY).toInt()

                    if (abs(dx) > dp(5) || abs(dy) > dp(5)) {
                        moved = true
                        touchHandler.removeCallbacks(longPressAction)
                    }

                    if (moved) {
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

                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    touchHandler.removeCallbacks(longPressAction)
                    return true
                }
            }
            return true
        }
    }

'''
s = s[:start] + listener + s[end:]

p.write_text(s)

print("BERHASIL:")
print("- App picker mengumpulkan semua batch aplikasi.")
print("- Panel dibuka dengan long-press 500 ms.")
print("- Single-tap tidak membuka panel.")
print("- Drag handle tetap berfungsi.")
print("Backup:", backup)
