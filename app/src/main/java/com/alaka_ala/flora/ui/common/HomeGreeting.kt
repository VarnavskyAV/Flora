package com.alaka_ala.flora.ui.common

import java.time.LocalTime

/** Приветствие для шапки главной страницы. */
fun homeGreeting(): String {
    val hour = LocalTime.now().hour
    return when (hour) {
        in 5..11 -> "Доброе утро"
        in 12..17 -> "Добрый день"
        in 18..22 -> "Добрый вечер"
        else -> "Доброй ночи"
    }
}
