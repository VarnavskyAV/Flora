package com.alaka_ala.flora.domain.player.source.collapse

import android.content.Context
import androidx.annotation.StringRes
import com.alaka_ala.flora.R

/**
 * Предпочтительный поток источника Collapse.
 *
 * Это не жёсткий выбор файла: если указанного потока нет у фильма или серии,
 * загрузчик берёт следующий совместимый вариант из [fallbackOrder].
 */
enum class CollapseStreamPreference(
    val key: String,
    @StringRes val titleRes: Int,
    @StringRes val descriptionRes: Int,
) {
    Dasha(
        key = "dasha",
        titleRes = R.string.collapse_stream_dasha_title,
        descriptionRes = R.string.collapse_stream_dasha_desc,
    ),
    Dash(
        key = "dash",
        titleRes = R.string.collapse_stream_dash_title,
        descriptionRes = R.string.collapse_stream_dash_desc,
    ),
    Hls(
        key = "hls",
        titleRes = R.string.collapse_stream_hls_title,
        descriptionRes = R.string.collapse_stream_hls_desc,
    );

    /** Может ли этот вариант привести к выбору AV1-потока. */
    val selectsAv1: Boolean get() = this == Dasha

    companion object {
        fun fromKey(key: String?): CollapseStreamPreference =
            entries.firstOrNull { it.key == key } ?: Dasha
    }
}

/** Небольшое техническое предпочтение, не привязанное к профилю пользователя. */
class CollapsePlaybackPreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        FILE_NAME,
        Context.MODE_PRIVATE,
    )

    fun getPreferredStream(): CollapseStreamPreference =
        CollapseStreamPreference.fromKey(preferences.getString(STREAM_KEY, null))

    fun setPreferredStream(preference: CollapseStreamPreference) {
        preferences.edit().putString(STREAM_KEY, preference.key).apply()
    }

    private companion object {
        const val FILE_NAME = "collapse_playback"
        const val STREAM_KEY = "preferred_stream"
    }
}
