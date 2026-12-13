from pathlib import Path
import shutil

BASE = Path("app/src/main")
ACT = BASE / "java/com/xiaochuang/freeform/manager/ui/setting/SettingActivity.kt"
XML = BASE / "res/layout/activity_setting.xml"
SVC = BASE / "java/com/xiaochuang/freeform/manager/sidebar/SidebarService.kt"

for f in (ACT, XML, SVC):
    if not f.exists():
        raise SystemExit(f"File tidak ditemukan: {f}")
    shutil.copy2(f, str(f) + ".sidebar-backup")

# ---------- XML ----------
x = XML.read_text()

if 'android:id="@+id/sidebarSettingsBlock"' not in x:
    block = """
            <LinearLayout
                android:id="@+id/sidebarSettingsBlock"
                android:layout_width="0dp"
                android:layout_height="wrap_content"
                android:layout_marginTop="20dp"
                android:orientation="vertical"
                app:layout_constraintTop_toBottomOf="@id/s_forceShowIME"
                app:layout_constraintStart_toStartOf="parent"
                app:layout_constraintEnd_toEndOf="parent">

                <TextView
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:text="SIDEBAR SETTINGS"
                    android:textSize="18sp"
                    android:textStyle="bold"
                    android:paddingBottom="8dp"/>

                <com.google.android.material.materialswitch.MaterialSwitch
                    android:id="@+id/s_sidebarEnabled"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:text="Enable Sidebar"/>

                <com.google.android.material.materialswitch.MaterialSwitch
                    android:id="@+id/s_sidebarRight"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:text="Posisi kanan"/>

                <com.google.android.material.materialswitch.MaterialSwitch
                    android:id="@+id/s_sidebarAutoHide"
                    android:layout_width="match_parent"
                    android:layout_height="wrap_content"
                    android:text="Auto hide panel"/>

                <TextView android:id="@+id/tvSidebarOffset"
                    android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:text="Jarak dari tepi: 16 dp"/>
                <com.google.android.material.slider.Slider
                    android:id="@+id/sliderSidebarOffset"
                    android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:valueFrom="0" android:valueTo="80" android:stepSize="1"/>

                <TextView android:id="@+id/tvSidebarVertical"
                    android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:text="Posisi vertikal: 50%"/>
                <com.google.android.material.slider.Slider
                    android:id="@+id/sliderSidebarVertical"
                    android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:valueFrom="0" android:valueTo="100" android:stepSize="1"/>

                <TextView android:id="@+id/tvSidebarHeight"
                    android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:text="Panjang handle: 64 dp"/>
                <com.google.android.material.slider.Slider
                    android:id="@+id/sliderSidebarHeight"
                    android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:valueFrom="40" android:valueTo="120" android:stepSize="1"/>

                <TextView android:id="@+id/tvSidebarTouch"
                    android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:text="Area sentuh: 40 dp"/>
                <com.google.android.material.slider.Slider
                    android:id="@+id/sliderSidebarTouch"
                    android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:valueFrom="24" android:valueTo="64" android:stepSize="1"/>

                <TextView android:id="@+id/tvSidebarWidth"
                    android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:text="Ketebalan visual: 5 dp"/>
                <com.google.android.material.slider.Slider
                    android:id="@+id/sliderSidebarWidth"
                    android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:valueFrom="2" android:valueTo="12" android:stepSize="1"/>

                <TextView android:id="@+id/tvSidebarPanel"
                    android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:text="Lebar panel: 230 dp"/>
                <com.google.android.material.slider.Slider
                    android:id="@+id/sliderSidebarPanel"
                    android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:valueFrom="160" android:valueTo="320" android:stepSize="1"/>

                <TextView android:id="@+id/tvSidebarHandleOpacity"
                    android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:text="Transparansi handle: 86%"/>
                <com.google.android.material.slider.Slider
                    android:id="@+id/sliderSidebarHandleOpacity"
                    android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:valueFrom="0" android:valueTo="100" android:stepSize="1"/>

                <TextView android:id="@+id/tvSidebarPanelOpacity"
                    android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:text="Transparansi panel: 92%"/>
                <com.google.android.material.slider.Slider
                    android:id="@+id/sliderSidebarPanelOpacity"
                    android:layout_width="match_parent" android:layout_height="wrap_content"
                    android:valueFrom="0" android:valueTo="100" android:stepSize="1"/>
            </LinearLayout>
"""

    anchor = '            <TextView\n                android:id="@+id/textView3"'
    if anchor not in x:
        raise SystemExit("XML: textView3 tidak ditemukan.")

    x = x.replace(anchor, block + "\n" + anchor, 1)
    x = x.replace(
        'app:layout_constraintTop_toBottomOf="@id/s_forceShowIME" />',
        'app:layout_constraintTop_toBottomOf="@id/sidebarSettingsBlock" />',
        1
    )

XML.write_text(x)

# ---------- SETTING ACTIVITY ----------
a = ACT.read_text()

if "private fun initSidebarSettings()" not in a:
    if "initData()" not in a:
        raise SystemExit("SettingActivity: initData() tidak ditemukan.")

    a = a.replace(
        "initData()",
        "initData()\n        initSidebarSettings()",
        1
    )

    method = r'''
    private fun initSidebarSettings() {
        val b = binding ?: return
        val prefs = getSharedPreferences("sidebar_settings", MODE_PRIVATE)

        fun isRunning(): Boolean {
            val manager = getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager
            return manager.getRunningServices(Int.MAX_VALUE).any {
                it.service.className ==
                    com.xiaochuang.freeform.manager.sidebar.SidebarService::class.java.name
            }
        }

        fun applySettings() {
            if (isRunning()) {
                startService(
                    android.content.Intent(
                        this,
                        com.xiaochuang.freeform.manager.sidebar.SidebarService::class.java
                    ).apply {
                        action =
                            com.xiaochuang.freeform.manager.sidebar.SidebarService.ACTION_APPLY_SETTINGS
                    }
                )
            }
        }

        b.sSidebarEnabled.isChecked = isRunning()
        b.sSidebarRight.isChecked = prefs.getBoolean("right_side", false)
        b.sSidebarAutoHide.isChecked = prefs.getBoolean("auto_hide", true)

        b.sSidebarEnabled.setOnCheckedChangeListener { _, enabled ->
            val intent = android.content.Intent(
                this,
                com.xiaochuang.freeform.manager.sidebar.SidebarService::class.java
            )
            if (enabled) {
                if (android.provider.Settings.canDrawOverlays(this)) {
                    startService(intent)
                } else {
                    b.sSidebarEnabled.isChecked = false
                    startActivity(
                        android.content.Intent(
                            android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            android.net.Uri.parse("package:$packageName")
                        )
                    )
                }
            } else {
                stopService(intent)
            }
        }

        b.sSidebarRight.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("right_side", checked).apply()
            applySettings()
        }

        b.sSidebarAutoHide.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("auto_hide", checked).apply()
        }

        fun bindSlider(
            slider: com.google.android.material.slider.Slider,
            label: android.widget.TextView,
            key: String,
            default: Int,
            title: String,
            suffix: String = ""
        ) {
            slider.value = prefs.getInt(key, default).toFloat()

            fun updateLabel(value: Float) {
                label.text = "$title: ${value.toInt()}$suffix"
            }
            updateLabel(slider.value)

            slider.addOnChangeListener { _, value, _ ->
                updateLabel(value)
            }

            slider.addOnSliderTouchListener(
                object : com.google.android.material.slider.Slider.OnSliderTouchListener {
                    override fun onStartTrackingTouch(
                        slider: com.google.android.material.slider.Slider
                    ) {}

                    override fun onStopTrackingTouch(
                        slider: com.google.android.material.slider.Slider
                    ) {
                        prefs.edit().putInt(key, slider.value.toInt()).apply()
                        applySettings()
                    }
                }
            )
        }

        bindSlider(b.sliderSidebarOffset, b.tvSidebarOffset,
            "edge_offset", 16, "Jarak dari tepi", " dp")
        bindSlider(b.sliderSidebarVertical, b.tvSidebarVertical,
            "vertical_position", 50, "Posisi vertikal", "%")
        bindSlider(b.sliderSidebarHeight, b.tvSidebarHeight,
            "handle_height", 64, "Panjang handle", " dp")
        bindSlider(b.sliderSidebarTouch, b.tvSidebarTouch,
            "touch_width", 40, "Area sentuh", " dp")
        bindSlider(b.sliderSidebarWidth, b.tvSidebarWidth,
            "visible_width", 5, "Ketebalan visual", " dp")
        bindSlider(b.sliderSidebarPanel, b.tvSidebarPanel,
            "panel_width", 230, "Lebar panel", " dp")
        bindSlider(b.sliderSidebarHandleOpacity, b.tvSidebarHandleOpacity,
            "handle_opacity", 86, "Transparansi handle", "%")
        bindSlider(b.sliderSidebarPanelOpacity, b.tvSidebarPanelOpacity,
            "panel_opacity", 92, "Transparansi panel", "%")
    }

'''
    anchor = "    override fun onDestroy()"
    if anchor not in a:
        raise SystemExit("SettingActivity: onDestroy() tidak ditemukan.")

    a = a.replace(anchor, method + anchor, 1)

ACT.write_text(a)

# ---------- SIDEBAR SERVICE ----------
s = SVC.read_text()

old = '''    private val rightSide get() = prefs.getBoolean("right_side", false)
    private val autoHide get() = prefs.getBoolean("auto_hide", true)
    private val handleHeight get() = prefs.getInt("handle_height", 64)
    private val handleWidth get() = prefs.getInt("handle_width", 5)
    private val panelWidth get() = prefs.getInt("panel_width", 230)
    private val opacity get() = prefs.getInt("opacity", 235)'''

new = '''    private val rightSide get() = prefs.getBoolean("right_side", false)
    private val autoHide get() = prefs.getBoolean("auto_hide", true)
    private val handleHeight get() = prefs.getInt("handle_height", 64)
    private val handleWidth get() = prefs.getInt("visible_width", prefs.getInt("handle_width", 5))
    private val touchWidth get() = prefs.getInt("touch_width", 40)
    private val panelWidth get() = prefs.getInt("panel_width", 230)
    private val edgeOffset get() = prefs.getInt("edge_offset", 16)
    private val verticalPosition get() = prefs.getInt("vertical_position", 50)
    private val handleOpacity get() = prefs.getInt("handle_opacity", 86)
    private val opacity get() = prefs.getInt("panel_opacity", 92)'''

if old not in s:
    raise SystemExit("SidebarService: getter lama tidak ditemukan.")
s = s.replace(old, new, 1)

s = s.replace(
    'class SidebarService : LifecycleService() {',
    '''class SidebarService : LifecycleService() {
    companion object {
        const val ACTION_APPLY_SETTINGS =
            "com.xiaochuang.freeform.action.APPLY_SIDEBAR_SETTINGS"
    }''',
    1
)

s = s.replace(
    '''        handle = View(this).apply {
            background = bg(Color.WHITE, 8)
            alpha = 0.85f
            setOnTouchListener(DragListener())
        }''',
    '''        handle = View(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            setOnTouchListener(DragListener())
        }''',
    1
)

s = s.replace(
    'background = bg(Color.argb(opacity, 30, 30, 38), 18)',
    'background = bg(Color.argb(opacity * 255 / 100, 30, 30, 38), 18)',
    1
)

old = '''    private fun updateHandle() {
        handle.layoutParams = LinearLayout.LayoutParams(
            dp(handleWidth),
            dp(handleHeight)
        )
        handle.alpha = prefs.getInt("handle_alpha", 220) / 255f
    }'''

new = '''    private fun updateHandle() {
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
    }'''

if old not in s:
    raise SystemExit("SidebarService: updateHandle tidak cocok.")
s = s.replace(old, new, 1)

old = '''        if (rightSide) {
            root.addView(panel, panelParams)
            root.addView(handle)
            params.gravity = Gravity.END or Gravity.CENTER_VERTICAL
        } else {
            root.addView(handle)
            root.addView(panel, panelParams)
            params.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        }

        if (attached) {'''

new = '''        if (rightSide) {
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

        if (attached) {'''

if old not in s:
    raise SystemExit("SidebarService: updateSide tidak cocok.")
s = s.replace(old, new, 1)

old = '''        super.onStartCommand(intent, flags, startId)
        return START_STICKY'''

new = '''        super.onStartCommand(intent, flags, startId)

        if (intent?.action == ACTION_APPLY_SETTINGS && attached) {
            updateHandle()
            panel.layoutParams = LinearLayout.LayoutParams(
                dp(panelWidth), dp(390)
            ).apply { marginStart = dp(7) }
            panel.background = bg(Color.argb(opacity * 255 / 100, 30, 30, 38), 18)
            updateSide()
        }

        return START_STICKY'''

if old not in s:
    raise SystemExit("SidebarService: onStartCommand tidak cocok.")
s = s.replace(old, new, 1)

SVC.write_text(s)

print("PATCH BERHASIL")
print("Backup tersimpan dengan akhiran .sidebar-backup")
