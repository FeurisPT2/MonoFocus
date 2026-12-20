package com.monofocus.ui

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import com.monofocus.R
import com.monofocus.service.MonoFocusTileService

internal fun requestMonoFocusTile(context: Context, message: (String) -> Unit) {
    val instructions = "Kéo thanh Cài đặt nhanh xuống, chọn Chỉnh sửa rồi kéo ô MonoFocus vào bảng."
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        message(instructions)
        return
    }
    val manager = context.getSystemService(StatusBarManager::class.java) ?: return message(instructions)
    try {
        manager.requestAddTileService(
            ComponentName(context, MonoFocusTileService::class.java),
            context.getString(R.string.qs_tile_label),
            Icon.createWithResource(context, R.drawable.ic_monofocus_tile),
            context.mainExecutor,
        ) { result ->
            when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> message("Đã thêm ô MonoFocus")
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> message("Ô MonoFocus đã có trong Cài đặt nhanh")
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> Unit
                else -> message(instructions)
            }
        }
    } catch (_: RuntimeException) {
        message(instructions)
    }
}
