package com.propresets.camera.profiles.ui

import com.propresets.camera.profiles.model.CaptureVariant
import com.propresets.camera.profiles.model.PhotoProfile
import org.junit.Assert.*
import org.junit.Test

class GuidePresentationTest {
    private fun profile(warnings: List<String> = emptyList()) = PhotoProfile(
        id = "custom.test", name = "Prueba", categoryId = "general", description = "Descripción", intent = "Uso",
        recommendedConditions = listOf("Sujeto quieto"), warnings = warnings, tripodRecommendation = null,
        lensRecommendation = null, adaptationRules = emptyList(), parameters = emptyList(), isFactory = false,
        factoryVersion = null, derivedFromFactoryId = null, isFavorite = false, sortOrder = 0,
        createdAtEpochMillis = 0, updatedAtEpochMillis = 0,
    )

    @Test fun technicalTextNeverBecomesAnInlineNote() {
        listOf("t = t_ref × (N/N_ref)²", "device_combination_supported", "Valores orientativos, capacidades sin confirmar.",
            "Usar únicamente controles presentes en la cámara y modo elegidos.").forEach {
            assertNull(GuidePresentation.usefulNote(it))
        }
        assertEquals("Comprueba las altas luces.", GuidePresentation.usefulNote("Comprueba las altas luces. Valores orientativos, capacidades sin confirmar."))
    }

    @Test fun safetyRemainsSeparateFromOptionalNotes() {
        val warning = "No apuntar al Sol sin un filtro solar certificado."
        val variant = CaptureVariant("a", "A", "", emptyList(), caution = warning)
        val p = profile(listOf(warning))
        assertEquals(listOf(warning), GuidePresentation.safetyNotes(p, variant))
        assertFalse(GuidePresentation.recommendations(null, p, variant).contains(warning))
        assertTrue(GuidePresentation.recommendations(null, p, variant).contains("Sujeto quieto"))
    }
}
