package com.xiaochuang.freeform.manager.ui.setting

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.preference.PreferenceManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import com.xiaochuang.freeform.R
import com.xiaochuang.freeform.common.gson
import com.xiaochuang.freeform.databinding.ActivitySettingBinding
import com.xiaochuang.freeform.manager.services.YAMFManagerProxy
import com.xiaochuang.freeform.common.model.Config as YAMFConfig

class SettingActivity : AppCompatActivity() {

    private var _binding: ActivitySettingBinding? = null
    private val binding get() = _binding

    companion object {
        val flags = listOf(
            "VIRTUAL_DISPLAY_FLAG_PUBLIC",                          // 1 << 0
            "VIRTUAL_DISPLAY_FLAG_PRESENTATION",                    // 1 << 1
            "VIRTUAL_DISPLAY_FLAG_SECURE",                          // 1 << 2
            "VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY",                // 1 << 3
            "VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR",                     // 1 << 4
            "VIRTUAL_DISPLAY_FLAG_CAN_SHOW_WITH_INSECURE_KEYGUARD", // 1 << 5
            "VIRTUAL_DISPLAY_FLAG_SUPPORTS_TOUCH",                  // 1 << 6
            "VIRTUAL_DISPLAY_FLAG_ROTATES_WITH_CONTENT",            // 1 << 7
            "VIRTUAL_DISPLAY_FLAG_DESTROY_CONTENT_ON_REMOVAL",      // 1 << 8
            "VIRTUAL_DISPLAY_FLAG_SHOULD_SHOW_SYSTEM_DECORATIONS",  // 1 << 9
            "VIRTUAL_DISPLAY_FLAG_TRUSTED",                         // 1 << 10
            "VIRTUAL_DISPLAY_FLAG_OWN_DISPLAY_GROUP",               // 1 << 11
            "VIRTUAL_DISPLAY_FLAG_ALWAYS_UNLOCKED",                 // 1 << 12
            "VIRTUAL_DISPLAY_FLAG_TOUCH_FEEDBACK_DISABLED",         // 1 << 13
        )
    }

    lateinit var config: YAMFConfig
    private val preference: SharedPreferences by lazy { PreferenceManager.getDefaultSharedPreferences(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        _binding = ActivitySettingBinding.inflate(layoutInflater)
        setContentView(binding?.root)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        initData()
        initSidebarSettings()
    }

    private fun initData() {
        binding?.apply {
            config = gson.fromJson(YAMFManagerProxy.configJson, YAMFConfig::class.java)
            etReduceDPI.setText(config.reduceDPI.toString())
            btnFlags.text = config.flags.toString()
            sColoerd.isChecked = config.coloredController
            sBackHome.isChecked = config.recentBackHome
            sShowIMEinWindow.isChecked = config.showImeInWindow
            etSizeH.setText(config.defaultWindowHeight.toString())
            etSizeW.setText(config.defaultWindowWidth.toString())
            sHookLauncherHookRecents.isChecked = config.hookLauncher.hookRecents
            sHookLauncherHookTaskbar.isChecked = config.hookLauncher.hookTaskbar
            sHookLauncherHookPopup.isChecked = config.hookLauncher.hookPopup
            sHookLauncherHookTransientTaskbar.isChecked = config.hookLauncher.hookTransientTaskbar
            sUseAppList.isChecked = preference.getBoolean("useAppList", true)
            sForceShowIME.isChecked = config.showForceShowIME
            sliderRounded.value = config.windowRoundedCorner.toFloat()
            sliderAnimationSpeed.value = config.animationSpeed
            tvRoundedValue.text = "${config.windowRoundedCorner}"
            tvAnimationSpeedValue.text = if (config.animationSpeed == 5100f){
                getString(R.string.default_speed)
            } else{
                "${config.animationSpeed.toFloat()}"
            }

            btnSurface.text = when (config.surfaceView) {
                0 -> {
                    "Texture View"
                }
                1 -> {
                    "Surface View"
                }
                else -> {
                    Log.d("reYAMF", "surfaceView: " + config.surfaceView.toString())
                    "Unavailable"
                }
            }

            btnWindowsfy.text = when (config.windowfy) {
                0 -> {
                    "Move Task"
                }
                1 -> {
                    "Start Activity"
                }
                2 -> {
                    "Hybrid"
                }
                else -> {
                    Log.d("reYAMF", "windowfy: " + config.windowfy.toString())
                    "Unavailable"
                }
            }

            btnFlags.setOnClickListener {
                val checks = BooleanArray(flags.size) { i ->
                    config.flags and (1 shl i) != 0
                }
                MaterialAlertDialogBuilder(this@SettingActivity)
                    .setMultiChoiceItems(flags.toTypedArray(), checks) { _, i, c ->
                        checks[i] = c
                        btnFlags.text = checks.foldIndexed(0) { i, f, b ->
                            if (b)
                                f + (1 shl i)
                            else
                                f
                        }.toString()
                    }
                    .setPositiveButton("about") { _, _ ->
                        startActivity(Intent(Intent.ACTION_VIEW).apply {
                            data = "https://cs.android.com/android/platform/superproject/+/master:frameworks/base/core/java/android/hardware/display/DisplayManager.java".toUri()
                        })
                    }
                    .show()
            }
            btnWindowsfy.setOnClickListener {
                PopupMenu(this@SettingActivity, btnWindowsfy).apply {
                    listOf("Move Task", "Start Activity", "Hybrid").forEach { i ->
                        menu.add(i).setOnMenuItemClickListener {
                            btnWindowsfy.text = i
                            true
                        }
                    }
                }.show()
            }
            btnSurface.setOnClickListener {
                PopupMenu(this@SettingActivity, btnSurface).apply {
                    listOf("Texture View", "Surface View").forEach { i ->
                        menu.add(i).setOnMenuItemClickListener {
                            btnSurface.text = i
                            true
                        }
                    }
                }.show()
            }
            sliderRounded.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
                override fun onStartTrackingTouch(slider: Slider) {}

                override fun onStopTrackingTouch(slider: Slider) {
                    tvRoundedValue.text = "${slider.value.toInt()}"
                    config.windowRoundedCorner = slider.value.toInt()
                    YAMFManagerProxy.updateConfig(gson.toJson(config))
                }
            })

            sliderAnimationSpeed.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
                override fun onStartTrackingTouch(slider: Slider) {}

                override fun onStopTrackingTouch(slider: Slider) {
                    tvAnimationSpeedValue.text = if (slider.value == 5100f){
                        getString(R.string.default_speed)
                    } else{
                        "${slider.value.toInt()}"
                    }
                    config.animationSpeed = slider.value
                    YAMFManagerProxy.updateConfig(gson.toJson(config))
                }
            })
        }
    }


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

    override fun onDestroy() {
        super.onDestroy()
        binding?.apply {
            config.reduceDPI = etReduceDPI.text.toString().toIntOrNull() ?: config.reduceDPI
            config.flags = btnFlags.text.toString().toIntOrNull() ?: config.flags
            config.surfaceView = when (val surface = btnSurface.text.toString()) {
                "Texture View" -> {
                    0
                }
                "Surface View" -> {
                    1
                }
                else -> {
                    Log.d("YAMF", "surface value: $surface")
                    0
                }
            }

            config.windowfy = when (val window = btnWindowsfy.text.toString()) {
                "Move Task" -> {
                    0
                }
                "Start Activity" -> {
                    1
                }
                "Hybrid" -> {
                    2
                }
                else -> {
                    Log.d("reYAMF", "window value: $window")
                    0
                }
            }
            config.coloredController = sColoerd.isChecked
            config.recentBackHome = sBackHome.isChecked
            config.showImeInWindow = sShowIMEinWindow.isChecked
            config.defaultWindowHeight = etSizeH.text.toString().toIntOrNull() ?: config.defaultWindowHeight
            config.defaultWindowWidth = etSizeW.text.toString().toIntOrNull() ?: config.defaultWindowWidth
            config.hookLauncher.hookRecents = sHookLauncherHookRecents.isChecked
            config.hookLauncher.hookTaskbar = sHookLauncherHookTaskbar.isChecked
            config.hookLauncher.hookPopup = sHookLauncherHookPopup.isChecked
            config.hookLauncher.hookTransientTaskbar = sHookLauncherHookTransientTaskbar.isChecked
            config.showForceShowIME = sForceShowIME.isChecked
            preference.edit().putBoolean("useAppList", sUseAppList.isChecked).apply()
            YAMFManagerProxy.updateConfig(gson.toJson(config))
        }
    }
}