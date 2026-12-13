from pathlib import Path
import re
import shutil

p = Path("app/src/main/java/com/xiaochuang/freeform/manager/sidebar/SidebarService.kt")
s = p.read_text()

pattern = r'    private inner class DragListener : View\.OnTouchListener \{.*?\n    \}'

replacement = r'''    private inner class DragListener : View.OnTouchListener {
        private var startX = 0f
        private var startY = 0f
        private var initialX = 0
        private var initialY = 0
        private var moved = false
        private var lastTapTime = 0L

        override fun onTouch(v: View, event: MotionEvent): Boolean {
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

                    if (abs(dx) > dp(5) || abs(dy) > dp(5)) {
                        moved = true
                        lastTapTime = 0L
                    }

                    params.x = initialX + if (rightSide) -dx else dx
                    params.y = initialY + dy

                    if (attached) {
                        try {
                            wm.updateViewLayout(root, params)
                        } catch (_: Exception) {}
                    }
                    return true
                }

                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        val now = android.os.SystemClock.uptimeMillis()

                        if (lastTapTime != 0L &&
                            now - lastTapTime <= 350L
                        ) {
                            lastTapTime = 0L
                            togglePanel()
                        } else {
                            lastTapTime = now
                        }
                    }
                    return true
                }

                MotionEvent.ACTION_CANCEL -> {
                    moved = false
                    return true
                }
            }
            return true
        }
    }'''

new_s, count = re.subn(pattern, lambda _: replacement, s, count=1, flags=re.S)

if count != 1:
    raise SystemExit("GAGAL: DragListener tidak ditemukan. File tidak diubah.")

shutil.copy2(p, str(p) + ".before-doubletap")
p.write_text(new_s)

print("BERHASIL: Double-tap aktif, single-tap diabaikan, drag tetap berfungsi.")
