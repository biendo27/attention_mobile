package dev.attention

import android.Manifest
import android.app.AlertDialog
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity(), AttentionPlatform {
    private val notifyPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        refresh(change())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        protectPreview(read())
        setContent { AttentionApp(this@MainActivity) }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    withContext(Dispatchers.IO) { checkBudget() }
                    delay(30_000)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refresh(change())
    }

    override val isIos = false
    override fun moment() = now()
    override fun read() = state()
    override fun update(change: (AttentionState) -> AttentionState) =
        this.change(transform = change).also(::protectPreview)

    private fun protectPreview(state: AttentionState) {
        if (state.hideGoal) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    override fun applications() = launcherChoices()
    override suspend fun usageMinutes() = withContext(Dispatchers.IO) { report(7) }
    override fun deleteHistory() {
        change(resetHistory = true) { it.clearHistory(now()) }
        clearViewerData()
        getSystemService(NotificationManager::class.java).cancelAll()
    }

    override fun status(access: Access): Grant = when {
        granted(access) -> Grant.GRANTED
        prefs.getBoolean(access.name, false) -> Grant.DENIED
        else -> Grant.UNKNOWN
    }

    override fun request(access: Access) {
        val state = read()
        val explanation = when (access) {
            Access.PROTECTION -> state.say(
                "Allow Attention in Accessibility to detect selected apps and show prompts or temporary blocks. After you choose Continue this time, Attention checks window changes across apps until you leave, without reading other apps’ content. Optional feed filtering inspects interface IDs on those screens. No screen content is stored or sent. Revoke access anytime in Settings.",
                "Cho phép Attention trong Trợ năng để nhận biết ứng dụng đã chọn và nhắc hoặc chặn tạm thời. Khi chọn Tiếp tục lần này, Attention chỉ theo dõi việc chuyển cửa sổ giữa các ứng dụng cho đến khi bạn rời đi, không đọc nội dung ứng dụng khác. Bộ lọc tùy chọn kiểm tra mã giao diện trên các màn hình này. Không lưu hay gửi nội dung màn hình. Có thể thu hồi quyền trong Cài đặt.")
            Access.USAGE -> state.say(
                "Usage access shows time spent in selected apps and checks your daily budget locally. Android grants access to all usage events. Only selected app totals are shown.",
                "Quyền truy cập dữ liệu sử dụng cho phép đọc sự kiện của mọi ứng dụng. Attention chỉ tính thời gian các ứng dụng đã chọn và kiểm tra hạn mức trên thiết bị.")
            Access.NOTIFICATIONS -> state.say("Allow local alerts at 80% and 100% of your budget.",
                "Cho phép nhắc khi đạt 80% và 100% hạn mức.")
        }
        AlertDialog.Builder(this).setTitle("Attention").setMessage(explanation)
            .setNegativeButton(state.say("Cancel", "Hủy"), null)
            .setPositiveButton(state.say("Continue", "Tiếp tục")) { _, _ -> requestSystem(access) }.show()
    }

    private fun requestSystem(access: Access) {
        val first = !prefs.getBoolean(access.name, false)
        prefs.edit().putBoolean(access.name, true).apply()
        val intent = when (access) {
            Access.PROTECTION -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            Access.USAGE -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:$packageName"))
                .takeIf { it.resolveActivity(packageManager) != null } ?: Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            Access.NOTIFICATIONS -> {
                if (Build.VERSION.SDK_INT >= 33 && (first ||
                    shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) &&
                    !granted(access)) {
                    notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    return
                }
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, read().say("Open system settings to manage access.",
                "Mở cài đặt hệ thống để quản lý quyền."), Toast.LENGTH_LONG).show()
        }
    }

    override fun open(viewer: Viewer) {
        startActivity(Intent(this, FilteredViewer::class.java).putExtra("viewer", viewer.name))
    }
}
