package com.breno2840.iptv.core.device

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration

/**
 * Detects common Android TV / television device declarations.
 * A manual preference can override this result at the application layer.
 */
object DeviceModeDetector {
    fun isTelevision(context: Context): Boolean {
        val packageManager = context.packageManager
        val hasLeanback = packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        val hasTelevision = packageManager.hasSystemFeature(PackageManager.FEATURE_TELEVISION)
        val isTelevisionUi =
            (context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) ==
                Configuration.UI_MODE_TYPE_TELEVISION

        return hasLeanback || hasTelevision || isTelevisionUi
    }
}
