package com.monofocus.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class OperationMode {
    NON_ROOT,
    ROOT,
}

@Serializable
enum class RootManagerType {
    NONE,
    MAGISK,
    KERNELSU,
    APATCH,
    GENERIC_SU,
}
