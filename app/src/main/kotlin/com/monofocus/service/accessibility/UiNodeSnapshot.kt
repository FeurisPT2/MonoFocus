package com.monofocus.service.accessibility

data class UiNodeSnapshot(
    val viewIdResourceName: String?,
    val className: String?,
    val text: String?,
    val contentDescription: String?,
    val isSelected: Boolean,
    val isClickable: Boolean,
    val isVisibleToUser: Boolean,
    val depth: Int,
    val boundsWidth: Int,
    val boundsHeight: Int,
    val isFocused: Boolean = false,
) {
    val idName: String?
        get() = viewIdResourceName
            ?.substringAfter(":id/", missingDelimiterValue = viewIdResourceName)
            ?.lowercase()
            ?.takeIf { it.isNotEmpty() }
}

data class WindowSnapshot(
    val packageName: String,
    val className: String?,
    val screenWidth: Int,
    val screenHeight: Int,
    val nodes: List<UiNodeSnapshot>,
)
