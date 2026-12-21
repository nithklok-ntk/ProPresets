package com.propresets.camera.profiles.model

import kotlin.math.floor

data class TimeLapseEstimate(
    val frameCount: Int,
    val outputDurationSeconds: Double,
    val accelerationFactor: Double,
    val exposureMayExceedInterval: Boolean,
    val processingMayExceedInterval: Boolean,
    val outputResolution: String? = null,
)

enum class TimeLapseDurationUnit(val seconds: Double) {
    SECONDS(1.0),
    MINUTES(60.0),
    HOURS(3_600.0),
}

object TimeLapseCalculator {
    const val MAX_SESSION_MINUTES = 10_080.0
    const val MAX_FRAME_COUNT = 100_000
    const val MAX_FRAMES_PER_SECOND = 120.0

    fun calculate(
        sessionMinutes: Double,
        intervalSeconds: Double,
        outputFramesPerSecond: Double,
        exposureSeconds: Double = 0.0,
        processingSeconds: Double = 0.0,
    ): TimeLapseEstimate? = calculate(
        sessionDuration = sessionMinutes,
        sessionUnit = TimeLapseDurationUnit.MINUTES,
        intervalDuration = intervalSeconds,
        intervalUnit = TimeLapseDurationUnit.SECONDS,
        outputFramesPerSecond = outputFramesPerSecond,
        exposureSeconds = exposureSeconds,
        processingSeconds = processingSeconds,
    )

    fun calculate(
        sessionDuration: Double,
        sessionUnit: TimeLapseDurationUnit,
        intervalDuration: Double,
        intervalUnit: TimeLapseDurationUnit,
        outputFramesPerSecond: Double,
        exposureSeconds: Double = 0.0,
        processingSeconds: Double = 0.0,
        outputResolution: String? = null,
    ): TimeLapseEstimate? {
        val values = listOf(sessionDuration, intervalDuration, outputFramesPerSecond, exposureSeconds, processingSeconds)
        if (values.any { !it.isFinite() }) return null
        if (sessionDuration <= 0.0 || intervalDuration <= 0.0 || outputFramesPerSecond <= 0.0 || outputFramesPerSecond > MAX_FRAMES_PER_SECOND) return null
        if (exposureSeconds < 0.0 || processingSeconds < 0.0) return null

        val sessionSeconds = sessionDuration * sessionUnit.seconds
        val intervalSeconds = intervalDuration * intervalUnit.seconds
        if (!sessionSeconds.isFinite() || sessionSeconds > MAX_SESSION_MINUTES * 60.0) return null
        val frameCountExact = sessionSeconds / intervalSeconds
        if (!frameCountExact.isFinite() || frameCountExact < 1.0 || frameCountExact > MAX_FRAME_COUNT) return null
        val frameCount = floor(frameCountExact).toInt()
        return TimeLapseEstimate(
            frameCount = frameCount,
            outputDurationSeconds = frameCount / outputFramesPerSecond,
            accelerationFactor = intervalSeconds * outputFramesPerSecond,
            exposureMayExceedInterval = exposureSeconds > 0.0 && exposureSeconds >= intervalSeconds,
            processingMayExceedInterval = processingSeconds > 0.0 && exposureSeconds + processingSeconds >= intervalSeconds,
            outputResolution = outputResolution?.takeIf(String::isNotBlank),
        )
    }
}
