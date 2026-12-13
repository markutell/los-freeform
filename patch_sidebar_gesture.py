from pathlib import Path
import shutil

base = Path("app/src/main")
xml = base / "res/layout/activity_setting.xml"
settings = base / "java/com/xiaochuang/freeform/manager/ui/setting/SettingActivity.kt"
service = base / "java/com/xiaochuang/freeform/manager/sidebar/SidebarService.kt"

files = [xml, settings, service]

for f in files:
    if not f.exists():
        raise SystemExit(f"ERROR: File tidak ditemukan: {f}")
    shutil.copy2(f, Path(str(f) + ".gesture-backup"))

def replace_once(path, old, new, label):
    data = path.read_text()
    count = data.count(old)
    if count != 1:
        raise SystemExit(
            f"ERROR: {label}: ditemukan {count} kecocokan, "
            "patch dibatalkan. File asli tetap aman."
        )
    path.write_text(data.replace(old, new, 1))
    print("OK:", label)

# =====================================================
# 1. XML SETTINGS
# =====================================================

replace_once(
    xml,
    '''                <com.google.android.material.materialswitch.MaterialSwitch
                    android:id="@+id/s_sidebarAutoHide"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:text="Auto hide panel"/>''',
    '''                <com.google.android.material.materialswitch.MaterialSwitch
                    android:id="@+id/s_sidebarAutoHide"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:text="Auto hide panel"/>

                <TextView
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:text="Gesture pemanggilan sidebar"
                    android:textStyle="bold"
                    android:paddingTop="12dp"
                    android:paddingBottom="4dp"/>

                <RadioGroup
                    android:id="@+id/rgSidebarGesture"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:orientation="vertical">

                    <RadioButton
                        android:id="@+id/rbSidebarDoubleTap"
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:text="Double Tap"
                        android:checked="true"/>

                    <RadioButton
                        android:id="@+id/rbSidebarLongPress"
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:text="Long Press"/>

                    <RadioButton
                        android:id="@+id/rbSidebarSwipe"
                        android:layout_width="match_parent"
                        android:layout_height="wrap_content"
                        android:text="Swipe ke arah tengah layar"/>
                </RadioGroup>''',
    "XML gesture options"
)

# =====================================================
# 2. SETTING ACTIVITY
# =====================================================

replace_once(
    settings,
    '''        b.sSidebarAutoHide.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("auto_hide", checked).apply()
        }''',
    '''        b.sSidebarAutoHide.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("auto_hide", checked).apply()
        }

        // Gesture pemanggilan sidebar
        when (prefs.getString("activation_gesture", "double_tap")) {
            "long_press" -> b.rbSidebarLongPress.isChecked = true
            "swipe" -> b.rbSidebarSwipe.isChecked = true
            else -> b.rbSidebarDoubleTap.isChecked = true
        }

        b.rgSidebarGesture.setOnCheckedChangeListener { _, checkedId ->
            val gesture = when (checkedId) {
                R.id.rbSidebarLongPress -> "long_press"
                R.id.rbSidebarSwipe -> "swipe"
                else -> "double_tap"
            }

            prefs.edit()
                .putString("activation_gesture", gesture)
                .apply()

            // Listener membaca preference langsung saat disentuh.
            // Tidak perlu restart service.
        }''',
    "SettingActivity gesture preference"
)

# =====================================================
# 3. SIDEBAR TOUCH LISTENER
# =====================================================

p = service
data = p.read_text()

start_marker = "    private inner class DragListener : View.OnTouchListener {"
end_marker = "\n    override fun onStartCommand("

start = data.find(start_marker)
end = data.find(end_marker, start + len(start_marker))

if start < 0 or end < 0:
    raise SystemExit("ERROR: DragListener tidak ditemukan. File tidak diubah.")

new_listener = r'''    private inner class DragListener : View.OnTouchListener {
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
'''

data = data[:start] + new_listener + data[end:]
p.write_text(data)
print("OK: SidebarService gesture listener")

print()
print("PATCH BERHASIL")
print("Backup file dibuat dengan akhiran .gesture-backup")
