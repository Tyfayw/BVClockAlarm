// 本文件由 AI 生成，未经人工完整审查

package com.tyfayw.bvclockalarm.core

/**
 * 权限门禁的判定结果。
 *
 * 由 MainActivity 计算，AppRoot 据此决定渲染说明页还是主界面。
 * 抽成独立类型是为了让「门禁 UI」与「Activity」解耦，避免互相 import。
 */
sealed interface GateState {

    /** 正在读取持久化状态，短暂过渡态（避免闪屏）。 */
    data object Loading : GateState

    /** 尚未同意或权限不齐，必须停留在说明页。 */
    data object Pending : GateState

    /** 用户点了「不同意」：保持阻断，并展示强化提示。 */
    data object Blocked : GateState

    /** 已同意且权限就绪，放行到主界面。 */
    data object Granted : GateState
}
