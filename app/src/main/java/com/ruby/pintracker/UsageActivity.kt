package com.ruby.pintracker

import android.app.Activity
import android.content.ComponentName
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.IBinder
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import rikka.shizuku.Shizuku
import kotlin.concurrent.thread

/** Danh sách mọi thứ đã tốn pin kể từ lần sạc đầy gần nhất. */
class UsageActivity : Activity() {
    private lateinit var list: LinearLayout
    private var shell: IShell? = null
    private var bound = false
    private var crash: String? = null

    private val args by lazy {
        Shizuku.UserServiceArgs(ComponentName(packageName, ShellService::class.java.name))
            .daemon(false)
            .processNameSuffix("shell")
            .version(packageManager.getPackageInfo(packageName, 0).versionCode)
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            shell = IShell.Stub.asInterface(binder)
            load()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            shell = null
            bound = false
        }
    }

    private val granted = Shizuku.OnRequestPermissionResultListener { _, _ -> connect() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Cái gì đang tốn pin"
        val pad = (16 * resources.displayMetrics.density).toInt()
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            addView(Button(this@UsageActivity).apply {
                text = "Cập nhật"
                setOnClickListener { connect() }
            })
            addView(list)
        }
        setContentView(ScrollView(this).apply {
            fitsSystemWindows = true
            addView(root)
        })
        Shizuku.addRequestPermissionResultListener(granted)
        CrashLog.take(this)?.let { crash = it }
    }

    override fun onResume() {
        super.onResume()
        connect()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(granted)
        if (bound && Shizuku.pingBinder()) Shizuku.unbindUserService(args, connection, true)
        super.onDestroy()
    }

    private fun connect() {
        // Lần trước bị văng thì hiện lỗi trước, bấm Cập nhật để đọc tiếp
        crash?.let {
            message("Lần trước app bị lỗi. Chụp màn hình này gửi để sửa, rồi bấm Cập nhật.\n\n$it")
            crash = null
            return
        }
        if (!Shizuku.pingBinder()) {
            message(
                "Shizuku chưa chạy.\n\n1. Cài app Shizuku từ CH Play.\n" +
                    "2. Mở Shizuku, chọn \"Gỡ lỗi không dây\" và làm theo hướng dẫn (cần Wi-Fi).\n" +
                    "3. Khi Shizuku báo đang chạy, quay lại đây bấm Cập nhật."
            )
            return
        }
        if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            if (Shizuku.shouldShowRequestPermissionRationale()) {
                message("Bạn đã từ chối quyền. Mở Shizuku, bật quyền cho \"Theo dõi pin\".")
            } else {
                message("Đang xin quyền, hãy bấm Cho phép.")
                Shizuku.requestPermission(1)
            }
            return
        }
        if (shell != null) load()
        else {
            message("Đang kết nối…")
            bound = true
            Shizuku.bindUserService(args, connection)
        }
    }

    private fun load() {
        val s = shell ?: return
        message("Đang đọc số liệu…")
        thread {
            val result = runCatching {
                val text = s.batteryStats()
                text to Usage.parse(text)
            }
            runOnUiThread {
                result.mapCatching { show(it.first, it.second) }
                    .onFailure { message("Lỗi, chụp màn hình này gửi để sửa:\n\n" + it.stackTraceToString().take(1500)) }
            }
        }
    }

    private fun message(text: String) {
        list.removeAllViews()
        row(text, 16f)
    }

    private fun row(text: String, size: Float = 17f) {
        list.addView(TextView(this).apply {
            this.text = text
            textSize = size
            setPadding(0, 12, 0, 12)
        })
    }

    private fun show(raw: String, r: Report) {
        list.removeAllViews()
        if (r.apps.isEmpty() && r.parts.isEmpty()) {
            row("Chưa đọc được số liệu. Chụp màn hình này gửi để sửa:\n\n" + raw.take(1500), 13f)
            return
        }
        val cap = r.capacity
        row("Tính từ lần sạc đầy gần nhất. Số là Android ước lượng." +
            (r.total?.let { "\nTổng đã tốn: khoảng ${amount(it, cap)}" } ?: ""), 15f)
        row("Ứng dụng và hệ thống", 20f)
        r.apps.filter { it.mah > 0 }.forEach { row("${appName(it.key)}: ${amount(it.mah, cap)}") }
        if (r.parts.isNotEmpty()) {
            row("Theo bộ phận máy", 20f)
            row("Đây là cùng lượng pin ở trên nhưng chia theo bộ phận, đừng cộng thêm.", 14f)
            r.parts.filter { it.mah > 0 }.forEach { row("${Usage.partName(it.key)}: ${amount(it.mah, cap)}") }
        }
    }

    private fun amount(mah: Double, capacity: Double?): String {
        val main = "${number(mah)} mAh"
        if (capacity == null) return main
        return "$main (${number(Usage.percent(mah, capacity))}% pin)"
    }

    private fun number(v: Double) = when {
        v >= 10 -> "${Math.round(v)}"
        v >= 0.1 -> "%.1f".format(v)
        v >= 0.01 -> "%.2f".format(v)
        else -> "dưới 0,01"
    }

    private fun appName(key: String): String {
        val uid = Usage.uid(key) ?: return key
        when (uid) {
            0 -> return "Lõi hệ thống"
            1000 -> return "Hệ thống Android"
        }
        val pm = packageManager
        // App thuộc không gian khác (app nhân bản, thư mục bảo mật) có thể không cho đọc tên
        val names = runCatching { pm.getPackagesForUid(uid) }.getOrNull()?.map {
            runCatching { pm.getApplicationLabel(pm.getApplicationInfo(it, 0)).toString() }.getOrDefault(it)
        }
        if (names.isNullOrEmpty()) return "Dịch vụ hệ thống ($key)"
        return if (names.size == 1) names[0] else "${names[0]} và ${names.size - 1} mục khác"
    }
}
