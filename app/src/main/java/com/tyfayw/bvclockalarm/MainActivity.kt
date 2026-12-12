// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.lifecycleScope
import com.tyfayw.bvclockalarm.core.AppContainer
import com.tyfayw.bvclockalarm.core.GateState
import com.tyfayw.bvclockalarm.permission.PermissionChecker
import com.tyfayw.bvclockalarm.ui.AppRoot
import com.tyfayw.bvclockalarm.ui.theme.BvClockAlarmTheme
import kotlinx.coroutines.launch

/**
 * 唯一的 Activity。
 *
 * 采用单 Activity + Compose Navigation 结构，响铃页也复用同一个 Activity，
 * 通过 `showWhenLocked` + `turnScreenOn` 让它在锁屏上直接弹出。
 *
 * 权限门禁的最终裁决在此处：
 * 只有「已点击同意」且「系统权限实时就绪」才渲染主界面，
 * 否则渲染 [com.tyfayw.bvclockalarm.ui.gate.PermissionGateScreen]。
 */
class MainActivity : ComponentActivity() {

    private val permissionChecker: PermissionChecker
        get() = AppContainer.instance.permissionChecker

    /** 门禁状态提在 Activity 作用域，保证从系统设置页返回后能重新判定。 */
    private var gateState by mutableStateOf<GateState>(GateState.Loading)

    /**
     * 通知权限申请 launcher。
     * 说明页只做告知，真正的系统弹窗在用户点击「同意并继续」之后按需触发。
     */
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                this,
                getString(R.string.gate_toast_notification_denied),
                Toast.LENGTH_LONG,
            ).show()
        }
        refreshGateState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // 响铃页需要能在锁屏上显示并点亮屏幕
        setShowWhenLocked(true)
        setTurnScreenOn(true)

        setContent {
            BvClockAlarmTheme {
                GateLifecycleWatcher(
                    onResume = { refreshGateState() },
                )

                AppRoot(
                    gateState = gateState,
                    onAgree = {
                        lifecycleScope.launch {
                            // 先记录同意，再逐项申请缺失的运行时权限
                            AppContainer.instance.settingsRepository.setPermissionAccepted(true)
                            grantMissingRuntimePermissions()
                            refreshGateState()
                        }
                    },
                    onDecline = {
                        // 「不同意」不是摆设：给出提示并保持阻断，不进入主界面
                        Toast.makeText(
                            this@MainActivity,
                            getString(R.string.gate_toast_declined),
                            Toast.LENGTH_LONG,
                        ).show()
                        // 清掉同意标记，避免用户下次启动时被「已同意」状态悄悄放行
                        lifecycleScope.launch {
                            AppContainer.instance.settingsRepository.setPermissionAccepted(false)
                        }
                        gateState = GateState.Blocked
                    },
                    onOpenNotificationSettings = {
                        permissionChecker.openNotificationSettings(this)
                    },
                    onOpenExactAlarmSettings = {
                        permissionChecker.openExactAlarmSettings(this)
                    },
                    onRequestIgnoreBatteryOptimizations = {
                        permissionChecker.requestIgnoreBatteryOptimizations(this)
                    },
                    onOpenFullScreenIntentSettings = {
                        permissionChecker.openFullScreenIntentSettings(this)
                    },
                )
            }
        }
    }

    /**
     * 每次回到前台重新判定门禁：用户可能在系统设置里撤销了权限。
     * 用 repeatOnLifecycle 而不是裸 onResume，确保协程随 Activity 生命周期取消。
     */
    private fun refreshGateState() {
        lifecycleScope.launch {
            gateState = resolveGateState()
        }
    }

    /**
     * 计算当前门禁状态。
     *
     * 规则：
     * - 未点击过同意 → 展示说明页；
     * - 已同意但系统权限缺失（被撤销）→ 清除同意标记并重新展示说明页；
     * - 已同意且权限齐全 → 放行。
     */
    private suspend fun resolveGateState(): GateState {
        val accepted = AppContainer.instance.settingsRepository.isPermissionAccepted()
        val granted = permissionChecker.allGranted(this)
        if (!accepted) return GateState.Pending
        if (!granted) {
            // 权限被撤销：回写 false，保证下次启动重新弹说明页
            AppContainer.instance.settingsRepository.setPermissionAccepted(false)
            return GateState.Pending
        }
        return GateState.Granted
    }

    /**
     * 逐项申请运行时权限，一次只弹需要的那个，不在说明页一次性全弹。
     * 目前只有通知权限属于运行时权限；精确闹钟与电池优化走系统设置页跳转。
     */
    private fun grantMissingRuntimePermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/**
 * 把「回到前台」事件转成回调，避免 MainActivity 直接覆写 onResume 造成状态与 Compose 脱节。
 */
@androidx.compose.runtime.Composable
private fun GateLifecycleWatcher(onResume: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            onResume()
        }
    }
}
