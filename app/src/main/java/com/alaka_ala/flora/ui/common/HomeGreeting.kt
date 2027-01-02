package com.alaka_ala.flora.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.alaka_ala.flora.R
import java.time.LocalTime

/** Приветствие для шапки главной страницы. */
@Composable
fun homeGreeting(): String {
    val hour = LocalTime.now().hour
    return when (hour) {
        in 5..11 -> stringResource(R.string.greeting_morning)
        in 12..17 -> stringResource(R.string.greeting_day)
        in 18..22 -> stringResource(R.string.greeting_evening)
        else -> stringResource(R.string.greeting_night)
    }
}
