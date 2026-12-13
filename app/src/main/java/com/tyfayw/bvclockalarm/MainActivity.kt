// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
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
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.lifecycleScope
import com.tyfayw.bvclockalarm.alarm.AlarmIntentArgs
import com.tyfayw.bvclockalarm.alarm.RingingSessionHolder
import com.tyfayw.bvclockalarm.core.AppContainer
import com.tyfayw.bvclockalarm.core.GateState
import com.tyfayw.bvclockalarm.data.db.AlarmEntity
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
     * 待进入的响铃页闹钟 id。
     *
     * 由 [com.tyfayw.bvclockalarm.alarm.RingingService] 的全屏通知 / 通知栏点击经
     * `Intent` extra 传入。渲染交给 [AppRoot] → [MainNavigationHost] 消费，
     * 消费后在此清空，避免配置变更重组时重复导航。
     *
     * 注意：这个字段只活在内存里，而 `handleAlarmIntent` 会把 extra 从 Intent 上摘掉
     * （防重复导航）。两者叠加的后果是：响铃中旋转屏幕 → Activity 重建 → extra 已没了、
     * 字段又是初值 null → 响铃覆盖层消失，但前台服务还在放声音，用户无处可关。
     * 因此重建时必须回落到 [RingingSessionHolder]，见 [restoreRingingSession]。
     */
    private var pendingRingingAlarmId by mutableStateOf<Long?>(null)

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

        // 冷启动场景：全屏通知点进来时 intent 只在 onCreate 里能拿到
        handleAlarmIntent(intent)
        // 配置变更（旋转/深色模式切换）重建时 intent 已被消费，靠会话把响铃页接回来
        restoreRingingSession()

        setContent {
            BvClockAlarmTheme {
                GateLifecycleWatcher(
                    onResume = { refreshGateState() },
                )

                AppRoot(
                    gateState = gateState,
                    pendingRingingAlarmId = pendingRingingAlarmId,
                    onRingingConsumed = { pendingRingingAlarmId = null },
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
     * 热启动场景：Activity 已在任务栈里（launchMode=singleTask），
     * 点通知不会重建，新 Intent 只从这里进来。
     *
     * 必须 `setIntent(intent)`，否则后续 `getIntent()` 仍返回旧 Intent，
     * 配置变更重建时会把上一轮的响铃参数再消费一遍。
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAlarmIntent(intent)
    }

    /**
     * 从 Intent 里取出「要弹哪个闹钟的响铃页」。
     *
     * 只认 [AlarmIntentArgs.EXTRA_ALARM_ID]；缺失或为 [AlarmEntity.ID_UNSET] 时保持 null，
     * 表示这次启动跟响铃无关（用户主动点图标、从设置页返回等）。
     * 真正的导航在 [AppRoot] 里做，这里只把意图翻译成状态。
     */
    private fun handleAlarmIntent(intent: Intent?) {
        // 用局部非空引用处理：intent 参数可空，下面既要读 extra 又要移除它，
        // 写成 intent?.xxx 会出现「读到了但改不了」的割裂，先统一判空更清楚。
        if (intent == null) return
        val alarmId = intent.getLongExtra(AlarmIntentArgs.EXTRA_ALARM_ID, AlarmEntity.ID_UNSET)
        if (alarmId == AlarmEntity.ID_UNSET) return
        pendingRingingAlarmId = alarmId
        // 消费掉 extra，避免 Activity 因配置变更重建时再次触发导航
        intent.removeExtra(AlarmIntentArgs.EXTRA_ALARM_ID)
    }

    /**
     * 配置变更重建后把响铃覆盖层接回来。
     *
     * 只在上面的 Intent 解析**没拿到**闹钟时才看会话：有 Intent 说明是用户主动点进来的
     * 一次新响铃，以 Intent 为准更可靠；没有 Intent 而进程里仍有活跃会话，
     * 说明是旋转/深浅色切换导致的重建，此时若不补，界面就与正在播放的铃声脱节。
     */
    private fun restoreRingingSession() {
        if (pendingRingingAlarmId != null) return
        val active = RingingSessionHolder.state.value ?: return
        pendingRingingAlarmId = active.alarmId
    }

    /**
     * 每次回到前台重新判定门禁：用户可能在系统设置里撤销了权限。
     * 用 repeatOnLifecycle 而不是裸 onResume，确保协程随 Activity 生命周期取消。
     *
     * 必须兜住异常：`gateState` 的初值是 [GateState.Loading]，
     * 而 Loading 在界面上只是一个空白 Box。若 DataStore 读或权限查询抛一次异常，
     * 状态就永远停在 Loading，用户看到的是永久白屏且无法自救。
     * 出错时回落到 Pending（最坏结果是多看一次说明页），好过白屏。
     */
    private fun refreshGateState() {
        lifecycleScope.launch {
            gateState = try {
                resolveGateState()
            } catch (e: Exception) {
                Log.e(TAG, "门禁状态判定失败，回落到说明页", e)
                GateState.Pending
            }
        }
    }

    /**
     * 计算当前门禁状态。
     *
     * 规则（方案 A：门禁只认「用户点过同意」，权限缺失交给主界面横幅提示）：
     * - 未点击过同意 → 展示说明页；
     * - 已同意，且检测到权限「从齐全变成缺失」→ 认定被用户撤销，清标记后重新展示说明页；
     * - 已同意 → 放行，即使权限没给全也不拦。
     *
     * 为什么必须区分「从没给过」和「给过又被撤销」：
     * 旧实现在「已同意但权限不齐」时无条件把 accepted 回写成 false。
     * 而点「同意并继续」的流程是「写 accepted=true → 弹系统授权框 → 立刻回来判定」，
     * 此刻权限必然还没批下来，于是刚写的同意立刻被自己清掉。
     * 结果是 Android 13+ 用户只要拒绝一次通知权限，就永远进不了 App。
     * 现在只有「上次齐、这次不齐」才算撤销，首次拒绝不会再自打自脸。
     */
    private suspend fun resolveGateState(): GateState {
        val settings = AppContainer.instance.settingsRepository
        val accepted = settings.isPermissionAccepted()
        if (!accepted) return GateState.Pending

        val granted = permissionChecker.allGranted(this)
        if (!granted && settings.isLastKnownAllGranted()) {
            // 权限曾经齐全、现在缺失 = 用户在系统设置里撤销了，按需求重新弹说明页
            settings.setPermissionAccepted(false)
            settings.setLastKnownAllGranted(false)
            return GateState.Pending
        }
        // 记录本次快照，供下次启动判断「是否发生了撤销」
        if (granted != settings.isLastKnownAllGranted()) {
            settings.setLastKnownAllGranted(granted)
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

    private companion object {
        const val TAG = "MainActivity"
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
