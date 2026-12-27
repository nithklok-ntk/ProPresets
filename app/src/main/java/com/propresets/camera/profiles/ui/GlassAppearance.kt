package com.propresets.camera.profiles.ui

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

internal data class GlassAppearance(val id: String, val background: Color, val surface: Color, val accent: Color, val text: Color, val muted: Color, val border: Color, val selectedBorder: Color, val overlayOpacity: Float, val sideOpacity: Float)
internal val glassAppearances = listOf(
    GlassAppearance("original", Color(0xFF08131e), Color(0xFF173d57), Color(0xFF5a9ac8), Color(0xFFffffff), Color(0xFFe1e5eb), Color(0xFF5a9ac8), Color(0xFF5a9ac8), 0.94f, 0.55f),
    GlassAppearance("obsidiana", Color(0xFF101014), Color(0xFF25232b), Color(0xFF773347), Color(0xFFffffff), Color(0xFFe1e5eb), Color(0xFF773347), Color(0xFF773347), 0.94f, 0.55f),
    GlassAppearance("cosmos", Color(0xFF090e25), Color(0xFF25234e), Color(0xFF8467cc), Color(0xFFffffff), Color(0xFFe1e5eb), Color(0xFF8467cc), Color(0xFF8467cc), 0.94f, 0.55f),
    GlassAppearance("naturaleza", Color(0xFF14221a), Color(0xFF344d32), Color(0xFF849b62), Color(0xFFffffff), Color(0xFFe1e5eb), Color(0xFF849b62), Color(0xFF849b62), 0.94f, 0.55f),
    GlassAppearance("golden", Color(0xFF302018), Color(0xFF75452c), Color(0xFFd59b54), Color(0xFFffffff), Color(0xFFe1e5eb), Color(0xFFd59b54), Color(0xFFd59b54), 0.94f, 0.55f),
    GlassAppearance("neon", Color(0xFF11101d), Color(0xFF38254d), Color(0xFFc83d9a), Color(0xFFffffff), Color(0xFFe1e5eb), Color(0xFFc83d9a), Color(0xFFc83d9a), 0.94f, 0.55f),
    GlassAppearance("cinema", Color(0xFF152a2c), Color(0xFF245359), Color(0xFFbd7447), Color(0xFFffffff), Color(0xFFe1e5eb), Color(0xFFbd7447), Color(0xFFbd7447), 0.94f, 0.55f),
    GlassAppearance("mono", Color(0xFF111111), Color(0xFF373737), Color(0xFF929292), Color(0xFFffffff), Color(0xFFe1e5eb), Color(0xFF929292), Color(0xFF929292), 0.94f, 0.55f),
    GlassAppearance("adventure", Color(0xFF22231a), Color(0xFF454c35), Color(0xFF917d50), Color(0xFFffffff), Color(0xFFe1e5eb), Color(0xFF917d50), Color(0xFF917d50), 0.94f, 0.55f),
)
internal val LocalGlassAppearance = compositionLocalOf { glassAppearances.first() }
