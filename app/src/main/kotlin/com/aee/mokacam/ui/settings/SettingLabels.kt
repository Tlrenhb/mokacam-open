package com.aee.mokacam.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.aee.mokacam.R
import com.aee.mokacam.data.camera.CameraProtocol.Keys

@Composable
fun settingTitle(key: String): String = when (key) {
    Keys.VIDEO_RESOLUTION -> stringResource(R.string.setting_title_video_resolution)
    Keys.VIDEO_QUALITY -> stringResource(R.string.setting_title_video_quality)
    Keys.VIDEO_STAMP -> stringResource(R.string.setting_title_video_stamp)
    Keys.VIDEO_FOV -> stringResource(R.string.setting_title_video_fov)
    Keys.PHOTO_SIZE -> stringResource(R.string.setting_title_photo_size)
    Keys.PHOTO_BURST_RATE -> stringResource(R.string.setting_title_photo_burst_rate)
    Keys.PHOTO_SELF_TIMER -> stringResource(R.string.setting_title_photo_self_timer)
    Keys.PHOTO_STAMP -> stringResource(R.string.setting_title_photo_stamp)
    Keys.LOOP_RECORD -> stringResource(R.string.setting_title_loop_record)
    Keys.BEEP -> stringResource(R.string.setting_title_beep)
    Keys.STATUS_LED -> stringResource(R.string.setting_title_status_led)
    Keys.TV_MODE -> stringResource(R.string.setting_title_tv_mode)
    Keys.LANGUAGE -> stringResource(R.string.setting_title_language)
    Keys.CAMERA_CLOCK -> stringResource(R.string.setting_title_camera_clock)
    Keys.SW_VERSION -> stringResource(R.string.setting_title_sw_version)
    else -> key
}

@Composable
fun settingValueLabel(key: String, value: String): String {
    if (value.isEmpty()) return value
    return when (key) {
        Keys.VIDEO_QUALITY -> when (value) {
            "sfine" -> stringResource(R.string.setting_value_super_bitrate)
            "fine" -> stringResource(R.string.setting_value_high_bitrate)
            "normal" -> stringResource(R.string.setting_value_normal_bitrate)
            else -> value
        }
        Keys.VIDEO_STAMP, Keys.PHOTO_STAMP -> when (value) {
            "off" -> stringResource(R.string.setting_value_off)
            "date" -> stringResource(R.string.setting_value_date)
            "time" -> stringResource(R.string.setting_value_time)
            "date/time" -> stringResource(R.string.setting_value_datetime)
            else -> value
        }
        Keys.VIDEO_FOV -> when (value) {
            "video_fov_wid" -> stringResource(R.string.setting_value_fov_ultra_wide)
            "video_fov_med" -> stringResource(R.string.setting_value_fov_wide)
            "video_fov_nar" -> stringResource(R.string.setting_value_fov_medium)
            "video_fov_zom" -> stringResource(R.string.setting_value_fov_narrow)
            else -> value
        }
        Keys.PHOTO_BURST_RATE -> when (value) {
            "off" -> stringResource(R.string.setting_value_off)
            else -> value.removeSuffix("p").toIntOrNull()
                ?.let { stringResource(R.string.setting_value_fps, it) } ?: value
        }
        Keys.PHOTO_SELF_TIMER -> when (value) {
            "off" -> stringResource(R.string.setting_value_off)
            else -> value.removeSuffix("s").toIntOrNull()
                ?.let { stringResource(R.string.setting_value_seconds, it) } ?: value
        }
        Keys.LOOP_RECORD -> when (value) {
            "off" -> stringResource(R.string.setting_value_off)
            else -> value.removeSuffix("s").toIntOrNull()
                ?.div(60)
                ?.let { stringResource(R.string.setting_value_minutes, it) } ?: value
        }
        Keys.BEEP -> when (value) {
            "off" -> stringResource(R.string.setting_value_off)
            "on" -> stringResource(R.string.setting_value_on)
            else -> value
        }
        Keys.STATUS_LED -> when (value) {
            "off", "setup_selflamp_off" -> stringResource(R.string.setting_value_off)
            "on", "setup_selflamp_on_" -> stringResource(R.string.setting_value_on)
            "setup_selflamp_on2" -> "2"
            else -> value
        }
        Keys.LANGUAGE -> when (value) {
            "language_chs" -> stringResource(R.string.setting_value_language_chs)
            "language_cht" -> stringResource(R.string.setting_value_language_cht)
            "language_eng" -> stringResource(R.string.setting_value_language_eng)
            "language_rus" -> stringResource(R.string.setting_value_language_rus)
            "language_ger" -> stringResource(R.string.setting_value_language_ger)
            "language_jap" -> stringResource(R.string.setting_value_language_jap)
            "language_fre" -> stringResource(R.string.setting_value_language_fre)
            "language_ita" -> stringResource(R.string.setting_value_language_ita)
            "language_spa" -> stringResource(R.string.setting_value_language_spa)
            "language_por" -> stringResource(R.string.setting_value_language_por)
            else -> value
        }
        else -> value
    }
}
