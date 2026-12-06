package com.alaka_ala.flora.ui.utils

import android.content.Context
import android.content.pm.PackageManager

fun Context.isAndroidTv(): Boolean =
    packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)