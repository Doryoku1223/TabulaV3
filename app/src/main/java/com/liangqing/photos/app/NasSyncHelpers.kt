// task: split-nassync-helpers
package com.liangqing.photos.app

/**
 * 动作的身份键：只需动作本身，与 ViewModel 的任何状态无关。
 *
 * 「继续上次」用它把已兑现的身份从本轮动作里摘掉（[com.liangqing.photos.sync.ExecutionCheckpoint]）。
 */
internal fun actionIdentityKey(action: com.liangqing.photos.sync.SyncAction): String = when (action) {
    is com.liangqing.photos.sync.SyncAction.MirrorNasDeletionToPhone -> action.identity.key
    is com.liangqing.photos.sync.SyncAction.MirrorPhoneDeletionToNas -> action.identity.key
    is com.liangqing.photos.sync.SyncAction.RewriteNasPaths -> action.identity.key
    is com.liangqing.photos.sync.SyncAction.IndexNewOnNas -> action.identity.key
    is com.liangqing.photos.sync.SyncAction.SkipUnresolved -> action.identity.key
    is com.liangqing.photos.sync.SyncAction.HoldForBulkGate -> action.identity.key
    is com.liangqing.photos.sync.SyncAction.QuarantineBacklog -> action.identity.key
}
