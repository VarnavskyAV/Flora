package com.alaka_ala.flora.ui.phone.screens.profile

import android.content.res.Resources
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.profile.model.ProfileFailure
import com.alaka_ala.flora.domain.profile.transfer.BackupTransferFailure
import com.alaka_ala.flora.domain.profile.ProfileRules
import java.text.DateFormat as JavaDateFormat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale

/** Даты и числа следуют языку устройства вместе с ресурсами интерфейса. */
val PROFILE_LOCALE: Locale get() = Locale.getDefault()

/** Показывает стандартный никнейм на языке интерфейса, даже если он сохранён по-русски. */
fun localizedProfileNickname(resources: Resources, nickname: String): String {
    val localizedDefault = resources.getString(R.string.profile_default_nickname)
    return if (nickname == ProfileRules.DEFAULT_NICKNAME || nickname == localizedDefault) {
        localizedDefault
    } else {
        nickname
    }
}

fun formatDuration(resources: Resources, seconds: Long): String {
    val safeSeconds = seconds.coerceAtLeast(0L)
    if (safeSeconds in 1L..59L) return resources.getString(R.string.profile_duration_less_minute)
    val totalMinutes = safeSeconds / 60L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0L && minutes > 0L ->
            resources.getString(R.string.profile_duration_hours_minutes, hours, minutes)

        hours > 0L -> resources.getString(R.string.profile_duration_hours, hours)
        else -> resources.getString(R.string.profile_duration_minutes, minutes)
    }
}

fun formatSpentTime(resources: Resources, seconds: Long): String {
    val safeSeconds = seconds.coerceAtLeast(0L)
    if (safeSeconds < 60L) return resources.getString(R.string.profile_time_less_minute)
    val totalMinutes = safeSeconds / 60L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0L) {
        resources.getString(R.string.profile_time_hours, hours, minutes)
    } else {
        resources.getString(R.string.profile_time_minutes, minutes)
    }
}

fun formatProfileDate(timestamp: Long): String =
    JavaDateFormat.getDateInstance(JavaDateFormat.LONG, PROFILE_LOCALE)
        .format(Date(timestamp))

fun formatExportDate(timestamp: Long): String =
    JavaDateFormat.getDateTimeInstance(
        JavaDateFormat.MEDIUM,
        JavaDateFormat.SHORT,
        PROFILE_LOCALE,
    ).format(Date(timestamp))

fun formatChartDate(date: LocalDate, showYear: Boolean): String {
    val pattern = if (showYear) "d MMMM yyyy" else "d MMMM"
    val millis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return SimpleDateFormat(pattern, PROFILE_LOCALE).format(Date(millis))
}

fun formatChartMonth(date: LocalDate): String {
    val millis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    return SimpleDateFormat("MMM", PROFILE_LOCALE).format(Date(millis)).trimEnd('.').lowercase(PROFILE_LOCALE)
}

fun formatStorageSize(resources: Resources, bytes: Long): String {
    val safe = bytes.coerceAtLeast(0L)
    val (value, unitRes) = when {
        safe < 1_024L -> safe.toDouble() to R.string.profile_storage_bytes
        safe < 1_024L * 1_024L -> safe / 1_024.0 to R.string.profile_storage_kb
        safe < 1_024L * 1_024L * 1_024L -> safe / (1_024.0 * 1_024.0) to R.string.profile_storage_mb
        else -> safe / (1_024.0 * 1_024.0 * 1_024.0) to R.string.profile_storage_gb
    }
    val number = NumberFormat.getNumberInstance(PROFILE_LOCALE).apply {
        maximumFractionDigits = 1
        minimumFractionDigits = 0
    }.format(value)
    return resources.getString(
        R.string.profile_storage_value,
        number,
        resources.getString(unitRes),
    )
}

fun weekdayName(resources: Resources, day: DayOfWeek): String = when (day) {
    DayOfWeek.MONDAY -> resources.getString(R.string.profile_weekday_monday)
    DayOfWeek.TUESDAY -> resources.getString(R.string.profile_weekday_tuesday)
    DayOfWeek.WEDNESDAY -> resources.getString(R.string.profile_weekday_wednesday)
    DayOfWeek.THURSDAY -> resources.getString(R.string.profile_weekday_thursday)
    DayOfWeek.FRIDAY -> resources.getString(R.string.profile_weekday_friday)
    DayOfWeek.SATURDAY -> resources.getString(R.string.profile_weekday_saturday)
    DayOfWeek.SUNDAY -> resources.getString(R.string.profile_weekday_sunday)
}

fun capitalized(text: String): String =
    text.replaceFirstChar { char ->
        if (char.isLowerCase()) char.titlecase(Locale.getDefault()) else char.toString()
    }

fun profileFailureText(resources: Resources, failure: ProfileFailure?): String = when (failure) {
    ProfileFailure.INVALID_JSON -> resources.getString(R.string.profile_import_error_json)
    ProfileFailure.INVALID_FORMAT -> resources.getString(R.string.profile_import_error_format)
    ProfileFailure.UNSUPPORTED_SCHEMA_VERSION ->
        resources.getString(R.string.profile_import_error_schema)

    ProfileFailure.CHECKSUM_MISMATCH -> resources.getString(R.string.profile_import_error_checksum)
    ProfileFailure.VALIDATION_FAILED, ProfileFailure.INVALID_NICKNAME ->
        resources.getString(R.string.profile_import_error_validation)

    ProfileFailure.IO_ERROR, ProfileFailure.NOT_FOUND ->
        resources.getString(R.string.profile_import_error_io)

    ProfileFailure.CONFIRMATION_REQUIRED, null ->
        resources.getString(R.string.profile_import_error_generic)
}

fun lanBackupFailureText(
    resources: Resources,
    failure: BackupTransferFailure?,
): String = when (failure) {
    BackupTransferFailure.NO_NETWORK -> resources.getString(R.string.lan_error_no_network)
    BackupTransferFailure.SERVER_FAILED -> resources.getString(R.string.lan_error_server_failed)
    BackupTransferFailure.TIMEOUT -> resources.getString(R.string.lan_error_timeout)
    BackupTransferFailure.CONNECTION_FAILED ->
        resources.getString(R.string.lan_error_connection_failed)

    BackupTransferFailure.WRONG_CODE -> resources.getString(R.string.lan_error_wrong_code)
    BackupTransferFailure.TOO_MANY_ATTEMPTS ->
        resources.getString(R.string.lan_error_too_many_attempts)

    BackupTransferFailure.EXPIRED -> resources.getString(R.string.lan_error_expired)
    BackupTransferFailure.BUSY -> resources.getString(R.string.lan_error_busy)
    BackupTransferFailure.UNSUPPORTED_PROTOCOL -> resources.getString(R.string.lan_error_protocol)
    BackupTransferFailure.INVALID_RESPONSE ->
        resources.getString(R.string.lan_error_invalid_response)

    BackupTransferFailure.RESPONSE_TOO_LARGE -> resources.getString(R.string.lan_error_too_large)
    BackupTransferFailure.PERMISSION_DENIED -> resources.getString(R.string.lan_error_permission)
    BackupTransferFailure.INVALID_CODE -> resources.getString(R.string.lan_error_invalid_code)
    BackupTransferFailure.INVALID_ADDRESS -> resources.getString(R.string.lan_error_invalid_address)
    BackupTransferFailure.CANCELLED -> resources.getString(R.string.lan_error_cancelled)
    BackupTransferFailure.UNKNOWN, null -> resources.getString(R.string.lan_error_unknown)
}

fun initialFromTitle(title: String): String {
    val trimmed = title.trim()
    return when {
        trimmed.isEmpty() -> "?"
        else -> trimmed.take(1).uppercase(Locale.getDefault())
    }
}

fun epochDayStartMillis(date: LocalDate): Long =
    date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun todayLocalDate(): LocalDate = Instant.now().atZone(ZoneId.systemDefault()).toLocalDate()
