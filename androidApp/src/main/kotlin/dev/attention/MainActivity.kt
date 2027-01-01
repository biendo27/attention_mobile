package dev.attention

import android.Manifest
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.core.content.edit
import androidx.core.net.toUri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.content.pm.PackageManager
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
        enableEdgeToEdge()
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

    override fun applyBarStyle(dark: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = false
        }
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

    override fun applicationIcon(id: String) = try {
        packageManager.getApplicationIcon(id).toBitmap(96, 96).asImageBitmap()
    } catch (_: PackageManager.NameNotFoundException) {
        null // The app may have been uninstalled while the picker was open.
    }

    override fun request(access: Access) {
        val first = !prefs.getBoolean(access.name, false)
        prefs.edit { putBoolean(access.name, true) }
        val intent = when (access) {
            Access.PROTECTION -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            Access.USAGE -> Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, "package:$packageName".toUri())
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
