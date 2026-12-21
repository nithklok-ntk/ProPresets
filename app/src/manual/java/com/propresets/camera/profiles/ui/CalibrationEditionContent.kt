package com.propresets.camera.profiles.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.propresets.camera.calibration.CalibrationRepository

/** No calibration screen is included in the manual edition. */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun CalibrationEditionContent(
    calibrationRepository: CalibrationRepository,
    serviceConnected: Boolean,
    onOpenCamera: () -> Unit,
    modifier: Modifier = Modifier,
) = Unit
