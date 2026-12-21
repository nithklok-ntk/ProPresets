package com.propresets.camera.profiles.catalog

import com.propresets.camera.profiles.model.ParameterState
import com.propresets.camera.profiles.model.ParameterValue
import com.propresets.camera.profiles.model.PhotoProfile
import com.propresets.camera.profiles.model.ProfileCategoryIds
import com.propresets.camera.profiles.model.ProfileIds
import com.propresets.camera.profiles.model.ProfileParameter
import com.propresets.camera.profiles.model.ProfileParameterKeys
import com.propresets.camera.profiles.model.ProfileParameterUnits
import com.propresets.camera.profiles.model.ProfileCaptureType
import com.propresets.camera.profiles.model.ProfileModality
import com.propresets.camera.profiles.model.ProfileCameraFacing

object FactoryProfileCatalog {
    private val frontCompatibleLegacySlugs = setOf(
        "factory.day-portrait", "factory.night-portrait", "factory.backlit-portrait", "factory.travel-photography",
        "factory.video-night-portrait", "factory.video-day-walk", "factory.video-social-media", "factory.video-travel",
        "factory.indoor-portrait", "factory.street-day", "factory.video-day-portrait",
    )
    private val legacyPhotoProfiles: List<PhotoProfile> = listOf(
        preset(
            "full-moon", "Luna llena", ProfileCategoryIds.ASTROPHOTOGRAPHY,
            "Detalle de la superficie lunar con luz intensa.", "Conservar textura y evitar quemar las zonas iluminadas.",
            iso = 100.0, shutterSeconds = 1.0 / 250, whiteBalance = "daylight", focus = "far", lens = "telephoto",
            conditions = "Luna alta y cielo despejado.", tripod = "Recomendado para encuadrar con teleobjetivo.",
            warning = "La exposición depende de la fase, altura y bruma; revisa el histograma.",
        ),
        preset(
            "crescent-moon", "Luna creciente", ProfileCategoryIds.ASTROPHOTOGRAPHY,
            "Punto de partida para registrar la parte iluminada de una luna creciente.", "Equilibrar detalle lunar y oscuridad del entorno.",
            iso = 200.0, shutterSeconds = 1.0 / 125, whiteBalance = "daylight", focus = "far", lens = "telephoto",
            conditions = "Crepúsculo o noche con la luna visible.", tripod = "Recomendado.",
            warning = "La parte oscura puede quedar sin detalle en una sola exposición.",
        ),
        preset(
            "quarter-moon", "Luna en cuarto", ProfileCategoryIds.ASTROPHOTOGRAPHY,
            "Punto de partida para el contraste de una luna en cuarto.", "Mantener bordes y sombras lunares definidos.",
            iso = 200.0, shutterSeconds = 1.0 / 100, whiteBalance = "daylight", focus = "far", lens = "telephoto",
            conditions = "Cielo estable y luna alta.", tripod = "Recomendado.",
            warning = "Ajusta la obturación para evitar sobreexposición en el borde iluminado.",
        ),
        preset(
            "lunar-eclipse", "Eclipse lunar", ProfileCategoryIds.ASTROPHOTOGRAPHY,
            "Punto de partida adaptable durante las fases de un eclipse.", "Aumentar exposición conforme disminuye la luz lunar.",
            iso = 800.0, shutterSeconds = 1.0 / 2, whiteBalance = "daylight", focus = "far", lens = "telephoto",
            conditions = "Eclipse visible y cámara estable.", tripod = "Necesario para tiempos largos.",
            warning = "La luminosidad cambia durante el eclipse; este perfil no se adapta automáticamente.",
        ),
        preset(
            "planets", "Planetas", ProfileCategoryIds.ASTROPHOTOGRAPHY,
            "Punto de partida para planetas brillantes y encuadres ampliados.", "Limitar movimiento y conservar una exposición baja.",
            iso = 800.0, shutterSeconds = 1.0 / 30, whiteBalance = "daylight", focus = "far", lens = "telephoto",
            conditions = "Planeta brillante, zoom óptico disponible y aire estable.", tripod = "Recomendado.",
            warning = "El tamaño aparente puede ser reducido; el zoom digital no recupera detalle.",
        ),
        preset(
            "stars", "Estrellas", ProfileCategoryIds.ASTROPHOTOGRAPHY,
            "Exposición inicial para estrellas puntuales en cielo oscuro.", "Captar estrellas sin alargar en exceso la exposición.",
            iso = 1600.0, shutterSeconds = 8.0, whiteBalance = "daylight", focus = "far", lens = "main",
            conditions = "Cielo oscuro, sin luna y cámara estable.", tripod = "Necesario.",
            warning = "Comprueba el límite de exposición y el arrastre de estrellas en esta cámara.",
        ),
        preset(
            "milky-way", "Vía Láctea", ProfileCategoryIds.ASTROPHOTOGRAPHY,
            "Punto de partida para la banda de la Vía Láctea en cielo oscuro.", "Recoger luz tenue preservando estrellas relativamente puntuales.",
            iso = 1600.0, shutterSeconds = 10.0, whiteBalance = "daylight", focus = "far", lens = "main",
            conditions = "Cielo oscuro, baja contaminación lumínica y lente principal.", tripod = "Necesario.",
            warning = "El brillo del cielo y el límite del sensor varían; puede aparecer ruido o movimiento.",
        ),
        preset(
            "star-trails", "Estelas de estrellas", ProfileCategoryIds.ASTROPHOTOGRAPHY,
            "Punto de partida para una toma larga de estrellas en movimiento.", "Registrar movimiento aparente con exposición prolongada.",
            iso = 800.0, shutterSeconds = 20.0, whiteBalance = "daylight", focus = "far", lens = "main",
            conditions = "Cielo oscuro y trípode fijo.", tripod = "Imprescindible.",
            warning = "Una sola exposición larga puede calentar el sensor; considera una secuencia manual.",
        ),
        preset(
            "day-landscape", "Paisaje diurno", ProfileCategoryIds.NATURE,
            "Punto de partida general para paisaje con luz de día.", "Mantener detalle y profundidad de campo aparente.",
            iso = 100.0, shutterSeconds = 1.0 / 250, whiteBalance = "daylight", focus = "auto", lens = "main",
            conditions = "Luz diurna estable.", tripod = null,
            warning = "Ajusta el enfoque al sujeto y protege las altas luces.",
        ),
        preset(
            "night-landscape", "Paisaje nocturno", ProfileCategoryIds.NATURE,
            "Exposición inicial para escenas nocturnas estáticas.", "Conservar sombras y reducir ruido con cámara estable.",
            iso = 800.0, shutterSeconds = 4.0, whiteBalance = "auto", focus = "far", lens = "main",
            conditions = "Escena estática y apoyo firme.", tripod = "Necesario.",
            warning = "Personas, hojas y agua pueden moverse durante la exposición.",
        ),
        preset(
            "sunrise", "Amanecer", ProfileCategoryIds.NATURE,
            "Punto de partida para luz baja y cálida al amanecer.", "Conservar gradaciones del cielo y tonos suaves.",
            iso = 200.0, shutterSeconds = 1.0 / 60, whiteBalance = "cloudy", focus = "auto", lens = "main",
            conditions = "Primeras luces y escena con poco movimiento.", tripod = "Recomendado.",
            warning = "La temperatura del color cambia rápidamente con la luz ambiente.",
        ),
        preset(
            "sunset", "Atardecer", ProfileCategoryIds.NATURE,
            "Punto de partida para conservar tonos cálidos del cielo.", "Evitar que el balance automático neutralice la luz dorada.",
            iso = 100.0, shutterSeconds = 1.0 / 125, whiteBalance = "cloudy", focus = "auto", lens = "main",
            conditions = "Cielo iluminado al final del día.", tripod = null,
            warning = "Revisa las sombras; el primer plano puede necesitar otra exposición.",
        ),
        preset(
            "mountains", "Montañas", ProfileCategoryIds.NATURE,
            "Punto de partida para paisaje de montaña con buena luz.", "Priorizar detalle y evitar vibración en focal larga.",
            iso = 100.0, shutterSeconds = 1.0 / 250, whiteBalance = "daylight", focus = "auto", lens = "main",
            conditions = "Luz diurna y atmósfera despejada.", tripod = "Recomendado para teleobjetivo.",
            warning = "La bruma puede reducir contraste; este perfil no aplica correcciones tonales.",
        ),
        preset(
            "waterfalls", "Cascadas", ProfileCategoryIds.NATURE,
            "Exposición inicial lenta para suavizar el movimiento del agua.", "Mostrar movimiento manteniendo cámara y entorno estables.",
            iso = 100.0, shutterSeconds = 0.5, whiteBalance = "daylight", focus = "auto", lens = "main",
            conditions = "Agua en movimiento y luz moderada o filtro adecuado.", tripod = "Imprescindible.",
            warning = "Con luz intensa, el tiempo elegido puede sobreexponer; no se incluye filtro ND.",
        ),
        preset(
            "macro", "Macro", ProfileCategoryIds.NATURE,
            "Punto de partida para sujetos pequeños a corta distancia.", "Conservar detalle con velocidad suficiente para reducir trepidación.",
            iso = 200.0, shutterSeconds = 1.0 / 125, whiteBalance = "auto", focus = "auto", lens = "macro",
            conditions = "Sujeto cercano y luz suficiente.", tripod = "Recomendado.",
            warning = "La profundidad de campo es muy reducida; enfoca sobre la zona importante.",
        ),
        preset(
            "wildlife", "Fauna", ProfileCategoryIds.NATURE,
            "Punto de partida para animales con movimiento moderado.", "Congelar movimientos breves usando focal larga.",
            iso = 400.0, shutterSeconds = 1.0 / 1000, whiteBalance = "auto", focus = "auto", lens = "telephoto",
            conditions = "Luz suficiente y sujeto visible.", tripod = "Recomendado para teleobjetivo.",
            warning = "Si la cámara no permite la velocidad, prioriza una velocidad menor antes que forzar ISO.",
        ),
        preset(
            "day-portrait", "Retrato diurno", ProfileCategoryIds.GENERAL,
            "Punto de partida para retrato con luz natural.", "Mantener tono de piel natural y velocidad cómoda.",
            iso = 100.0, shutterSeconds = 1.0 / 250, whiteBalance = "daylight", focus = "auto", lens = "main",
            conditions = "Sujeto quieto y luz suave.", tripod = null,
            warning = "La cámara nativa puede aplicar procesamiento de retrato propio.",
        ),
        preset(
            "night-portrait", "Retrato nocturno", ProfileCategoryIds.GENERAL,
            "Punto de partida para retrato con luz ambiente nocturna.", "Evitar movimiento del sujeto y conservar ambiente.",
            iso = 800.0, shutterSeconds = 1.0 / 125, whiteBalance = "auto", focus = "auto", lens = "main",
            conditions = "Sujeto quieto y luz ambiente suficiente.", tripod = "Opcional; el sujeto debe permanecer quieto.",
            warning = "El ruido y la reproducción del color dependen de la luz disponible.",
        ),
        preset(
            "street", "Fotografía urbana", ProfileCategoryIds.GENERAL,
            "Punto de partida flexible para escenas urbanas.", "Responder a sujetos que pueden moverse sin perder luz ambiente.",
            iso = 100.0, shutterSeconds = 1.0 / 500, whiteBalance = "auto", focus = "auto", lens = "main",
            conditions = "Exterior con luz diurna.", tripod = null,
            warning = "Revisa personas y vehículos; pueden requerir otra velocidad.",
        ),
        preset(
            "architecture", "Arquitectura", ProfileCategoryIds.GENERAL,
            "Punto de partida para líneas y fachadas estáticas.", "Mantener nitidez y una exposición consistente.",
            iso = 100.0, shutterSeconds = 1.0 / 125, whiteBalance = "daylight", focus = "auto", lens = "main",
            conditions = "Edificio estático y luz estable.", tripod = "Recomendado para interiores o poca luz.",
            warning = "La perspectiva y distorsión dependen de la lente y posición de cámara.",
        ),
        preset(
            "interiors", "Interiores", ProfileCategoryIds.GENERAL,
            "Punto de partida para interiores con luz disponible.", "Equilibrar la luz ambiente y evitar movimiento excesivo.",
            iso = 400.0, shutterSeconds = 1.0 / 30, whiteBalance = "auto", focus = "auto", lens = "main",
            conditions = "Escena interior estática.", tripod = "Recomendado si la luz es baja.",
            warning = "Fuentes de luz distintas pueden producir dominantes de color.",
        ),
        preset(
            "sports", "Deportes y movimiento", ProfileCategoryIds.GENERAL,
            "Punto de partida para sujetos rápidos con buena luz.", "Reducir el desenfoque de movimiento.",
            iso = 800.0, shutterSeconds = 1.0 / 1000, whiteBalance = "auto", focus = "auto", lens = "telephoto",
            conditions = "Acción rápida y luz suficiente.", tripod = "Opcional; sigue el movimiento con cuidado.",
            warning = "La velocidad alta puede elevar ISO; comprueba ruido y exposición.",
        ),
        preset(
            "light-trails", "Estelas de luz", ProfileCategoryIds.GENERAL,
            "Exposición inicial prolongada para registrar luces en movimiento.", "Mostrar rutas de luz en una escena estática.",
            iso = 100.0, shutterSeconds = 4.0, whiteBalance = "auto", focus = "auto", lens = "main",
            conditions = "Vehículos o luces en movimiento y cámara fija.", tripod = "Imprescindible.",
            warning = "Evita luces intensas en el encuadre para reducir altas luces quemadas.",
        ),
        preset(
            "long-exposure", "Larga exposición", ProfileCategoryIds.GENERAL,
            "Punto de partida para movimiento continuo en agua, nubes o luces.", "Acumular luz durante una toma estable.",
            iso = 50.0, shutterSeconds = 10.0, whiteBalance = "auto", focus = "auto", lens = "main",
            conditions = "Escena estática con movimiento y luz controlada.", tripod = "Imprescindible.",
            warning = "Comprueba el límite de obturación, la temperatura y la sobreexposición.",
        ),
    ).mapIndexed { index, profile -> profile.copy(sortOrder = index) }

    val profiles: List<PhotoProfile> = (
        legacyPhotoProfiles.map { profile ->
            val slug = profile.id.removePrefix(ProfileIds.FACTORY_PREFIX)
            profile.copy(
                categoryId = if (slug == "macro") ProfileCategoryIds.MACRO else profile.categoryId,
                tags = legacyTags(slug),
                adaptationRules = if (slug == "macro") profile.adaptationRules + listOf(
                    "Referencia macro: ISO 50–200, obturación 1/125 s y WB AUTO.",
                    "Usa enfoque cercano de precisión si está disponible; no fuerces la distancia mínima ni confundas recorte digital con aumento óptico.",
                ) else profile.adaptationRules,
            )
        } + photoAdditions() + videoProfiles() + timeLapseProfiles() + generalPhotoAdditions() +
        generalVideoAdditions() + generalTimeLapseAdditions() + frontPhotoProfiles() + frontVideoProfiles() + frontTimeLapseProfiles()
        + FactoryProfileEnhancementCatalog.newFactoryProfiles()
    ).mapIndexed { index, profile ->
        val frontSpecific = profile.requiredCameraFacing == ProfileCameraFacing.FRONT
        profile.copy(
            sortOrder = index,
            preferredCameraFacing = if (frontSpecific) ProfileCameraFacing.FRONT else ProfileCameraFacing.REAR,
            compatibleCameraFacings = when {
                frontSpecific -> profile.compatibleCameraFacings
                profile.id in frontCompatibleLegacySlugs -> setOf(ProfileCameraFacing.ANY)
                else -> setOf(ProfileCameraFacing.REAR)
            },
        )
    }

    init {
        require(profiles.size == 210)
        require(profiles.map(PhotoProfile::id).distinct().size == profiles.size)
        require(profiles.count { it.modality == ProfileModality.PHOTO } == 96)
        require(profiles.count { it.captureType == ProfileCaptureType.STANDARD_VIDEO } == 71)
        require(profiles.count { it.captureType == ProfileCaptureType.SLOW_MOTION } == 5)
        require(profiles.count { it.captureType == ProfileCaptureType.TIME_LAPSE } == 38)
        require(profiles.count { it.requiredCameraFacing == ProfileCameraFacing.FRONT } == 37)
    }

    private fun photoAdditions() = listOf(
        photo("planetary-conjunction", "Conjunción planetaria", "astrophotography", "astro", "night", "telephoto"),
        photo("starry-sky-landscape", "Paisaje con cielo estrellado", "astrophotography", "astro", "night", "tripod"),
        photo("forests", "Bosques", "nature", "nature", "day", "landscape"),
        photo("day-lakes-reflections", "Lagos y reflejos diurnos", "nature", "nature", "day", "landscape"),
        photo("night-city", "Ciudad nocturna", "general", "city", "night", "tripod"),
        photo("night-architecture", "Arquitectura nocturna", "general", "city", "night", "architecture", "tripod"),
        photo("night-street-handheld", "Calle nocturna sin trípode", "general", "city", "night", "handheld"),
        photo("blue-hour", "Hora azul", "general", "city", "night", "blue-hour"),
        photo("night-reflections", "Reflejos nocturnos", "general", "city", "night", "tripod"),
        photo("neon-lights", "Luces de neón", "general", "city", "night", "tripod"),
        photo("backlit-portrait", "Retrato a contraluz", "general", "portrait", "day"),
        photo("motorcycle-photography", "Fotografía de motocicletas", "general", "movement", "day", "telephoto"),
        photo("moving-vehicles", "Vehículos en movimiento", "general", "movement", "day", "telephoto"),
        photo("night-long-exposure", "Larga exposición nocturna", "general", "specialized", "night", "tripod"),
        photo("travel-photography", "Fotografía de viajes", "general", "specialized", "travel"),
        photo("night-handheld-photography", "Fotografía nocturna a pulso", "general", "specialized", "night", "handheld"),
        macroPhoto("macro-insects", "Macro de insectos", "insect", listOf(
            "Referencia inicial: ISO 100–800, obturación 1/500 s, WB AUTO.",
            "Enfoque manual de precisión o seguimiento solo si la cámara lo ofrece; usa iluminación suficiente y estabiliza el encuadre.",
        ), "subject-moving", "tripod"),
        macroPhoto("macro-flowers", "Macro de flores", "flower", listOf(
            "Referencia inicial: ISO 50–200, obturación 1/125 s, WB 5500 K.",
            "Enfoque manual de precisión; considera trípode si la flor y la superficie están estables.",
        ), "subject-still", "tripod"),
        macroPhoto("macro-water-drops", "Macro de gotas de agua", "water", listOf(
            "Referencia inicial: ISO 50–200, obturación 1/250 s, WB AUTO.",
            "Enfoque manual de precisión; adapta la iluminación al reflejo de cada gota.",
        ), "detail", "tripod"),
        macroPhoto("macro-textures", "Macro de texturas", "texture", listOf(
            "Referencia inicial: ISO 50–100, obturación 1/125 s, WB 5500 K.",
            "Enfoque manual de precisión; una superficie fija ayuda a mantener el plano enfocado.",
        ), "detail", "tripod"),
        macroPhoto("macro-extreme", "Macro extremo", "extreme", listOf(
            "Referencia inicial: ISO 50–200, obturación 1/125 s, WB AUTO.",
            "La distancia de trabajo y la profundidad de campo pueden ser muy reducidas; no fuerces el enfoque mínimo.",
        ), "detail", "tripod", "external-lens"),
    )

    private fun videoProfiles() = listOf(
        video("video-full-moon", "Luna llena", "astrophotography", "astro", "night"),
        video("video-crescent-moon", "Luna creciente", "astrophotography", "astro", "night"),
        video("video-quarter-moon", "Luna en cuarto", "astrophotography", "astro", "night"),
        video("video-lunar-eclipse", "Eclipse lunar", "astrophotography", "astro", "night"),
        video("video-planets", "Planetas", "astrophotography", "astro", "night", "telephoto"),
        video("video-planetary-conjunction", "Conjunción planetaria", "astrophotography", "astro", "night"),
        video("video-bright-stars", "Estrellas brillantes", "astrophotography", "astro", "night"),
        video("video-landscapes", "Paisajes", "nature", "nature", "day"),
        video("video-nature", "Naturaleza", "nature", "nature", "day"),
        video("video-sunrise-sunset", "Amanecer y atardecer", "nature", "nature", "day"),
        video("video-wildlife", "Fauna", "nature", "nature"),
        video("video-night-landscape", "Paisaje nocturno", "nature", "nature", "night"),
        video("video-day-city", "Ciudad diurna", "general", "city", "day"),
        video("video-night-city", "Ciudad nocturna", "general", "city", "night"),
        video("video-day-architecture", "Arquitectura diurna", "general", "city", "day", "architecture"),
        video("video-night-architecture", "Arquitectura nocturna", "general", "city", "night", "architecture"),
        video("video-blue-hour", "Hora azul", "general", "city", "night", "blue-hour"),
        video("video-night-portrait", "Retrato nocturno", "general", "portrait", "night"),
        video("video-interviews", "Entrevistas", "general", "portrait", "audio"),
        video("video-social-media", "Redes sociales", "general", "portrait", "social"),
        video("video-travel", "Viajes", "general", "travel", "movement"),
        video("video-day-motorcycle", "Motocicleta diurna", "general", "movement", "day"),
        video("video-night-motorcycle", "Motocicleta nocturna", "general", "movement", "night"),
        video("video-day-walk", "Caminata diurna", "general", "movement", "day", "handheld"),
        video("video-night-walk", "Caminata nocturna", "general", "movement", "night", "handheld"),
        video("video-sports-action", "Deportes y acción", "general", "movement", "day"),
        video("video-cinematic", "Cinematográfico", "general", "professional", "video"),
        video("video-cinematic-night", "Cinematográfico nocturno", "general", "professional", "night"),
        video("video-log", "Edición profesional LOG", "general", "professional", "log"),
        video("video-maximum-resolution", "Máxima resolución", "general", "professional", "resolution"),
        video("video-slow-motion", "Cámara lenta", "general", "professional", "slow-motion", type = ProfileCaptureType.SLOW_MOTION),
        macroVideo("video-macro-general", "Macro general", listOf(
            "Referencia inicial: 4K · 30 FPS · obturación 1/60 s · ISO 50–400.",
            "Prioriza enfoque manual de precisión, estabilidad y luz suficiente.",
        ), "detail"),
        macroVideo("video-macro-insects", "Macro de insectos", listOf(
            "Referencia inicial: 4K · 60 FPS · obturación 1/250 s · ISO 100–800.",
            "Usa seguimiento o bloqueo de enfoque únicamente si está disponible en el modo nativo.",
        ), "insect", "subject-moving"),
        macroVideo("video-macro-flowers", "Macro de flores", listOf(
            "Referencia inicial: 4K · 24 FPS · obturación 1/50 s · ISO 50–200.",
            "Enfoque manual de precisión y cámara estable; el viento puede mover el sujeto.",
        ), "flower", "subject-still"),
        macroVideo("video-macro-water-drops", "Macro de gotas de agua", listOf(
            "Referencia inicial: 4K · 60 FPS · obturación 1/250 s · ISO 100–800.",
            "Asegura luz suficiente y evita reflejos quemados.",
        ), "water", "detail"),
        macroVideo("video-macro-cinematic", "Macro cinematográfico", listOf(
            "Referencia inicial: 4K · 24 FPS · obturación 1/50 s · ISO 50–400.",
            "Estabiliza el encuadre y reduce cambios de enfoque innecesarios.",
        ), "texture"),
        macroVideo("video-macro-extreme", "Macro extremo", listOf(
            "Referencia inicial: 4K · 30 FPS · obturación 1/60 s · ISO 50–400.",
            "La distancia de trabajo y profundidad de campo pueden ser muy reducidas.",
        ), "extreme", "external-lens"),
        macroVideo("video-macro-slow-motion", "Macro en cámara lenta", listOf(
            "Referencia inicial: 1080p · 120 FPS · obturación 1/240 s · ISO 100–800.",
            "Revisa si la lente y el modo nativo admiten esa combinación; puede aumentar la necesidad de luz.",
        ), "detail", "slow-motion", type = ProfileCaptureType.SLOW_MOTION),
    )

    private fun timeLapseProfiles() = listOf(
        timeLapse("tl-starry-sky", "Cielo estrellado", "astro", "night", "tripod"),
        timeLapse("tl-milky-way", "Vía Láctea", "astro", "night", "tripod"),
        timeLapse("tl-meteor-shower", "Lluvia de meteoros", "astro", "night", "tripod"),
        timeLapse("tl-moonrise-set", "Salida y puesta de la Luna", "astro", "night", "tripod"),
        timeLapse("tl-starry-landscape", "Paisaje con cielo estrellado", "astro", "night", "tripod"),
        timeLapse("tl-clouds", "Movimiento de nubes", "nature", "day", "interval-2-5s", suggestion = "Intervalo orientativo: 2–5 s."),
        timeLapse("tl-sunrise", "Amanecer", "nature", "day", "interval-3-5s", suggestion = "Intervalo orientativo: 3–5 s."),
        timeLapse("tl-sunset", "Atardecer", "nature", "day", "interval-3-5s", suggestion = "Intervalo orientativo: 3–5 s."),
        timeLapse("tl-fog", "Movimiento de niebla", "nature", "day", "interval-2-5s", suggestion = "Intervalo orientativo: 2–5 s."),
        timeLapse("tl-day-city", "Ciudad diurna", "city", "day", "interval-1-3s", suggestion = "Intervalo orientativo: 1–3 s."),
        timeLapse("tl-night-city", "Ciudad nocturna", "city", "night", "interval-3-5s", suggestion = "Intervalo orientativo: 3–5 s; exposición de 1–2 s solo si la cámara y la escena lo permiten."),
        timeLapse("tl-urban-traffic", "Tráfico urbano", "city", "day", "interval-1-3s", suggestion = "Intervalo orientativo: 1–3 s."),
        timeLapse("tl-day-night-transition", "Transición día/noche", "city", "day", "interval-5-10s", suggestion = "Intervalo orientativo: 5–10 s."),
        timeLapse("tl-macro-flowering", "Floración", "macro", "flower", "tripod", suggestion = "Intervalo orientativo: 30–60 s; planifica iluminación y alimentación para sesiones largas."),
        timeLapse("tl-macro-germination", "Germinación y crecimiento", "macro", "growth", "tripod", suggestion = "Intervalo orientativo: 5–15 min; revisa almacenamiento, temperatura y estabilidad durante la sesión."),
        timeLapse("tl-macro-thaw-evaporation", "Deshielo y evaporación", "macro", "water", "tripod", suggestion = "Intervalo orientativo: 2–10 s; adapta exposición e iluminación a la escena."),
        timeLapse("tl-macro-crystallization", "Cristalización", "macro", "detail", "tripod", suggestion = "Intervalo orientativo: 10–60 s; fija el encuadre y vigila la iluminación y la temperatura."),
    )

    private fun generalPhotoAdditions() = listOf(
        rearPhoto("pets", "Mascotas", "events", "movement", "day", "subject-moving", guidance = listOf("Referencia: ISO 100–800, S 1/500 s; usa seguimiento o AF solo si está disponible.", "Sube la velocidad según el movimiento y la luz.")),
        rearPhoto("concerts", "Conciertos y espectáculos", "events", "night", "movement", guidance = listOf("Referencia: ISO 400–3200, S 1/125 s, enfoque automático si está disponible.", "Revisa luces del escenario y límites de ruido del sensor.")),
        rearPhoto("indoor-portrait", "Retrato en interiores", "portrait", "indoor", guidance = listOf("Referencia: ISO 100–800, S 1/125 s; prioriza enfoque al rostro si existe.", "El balance de blancos depende de la iluminación mixta.")),
        rearPhoto("street-day", "Fotografía callejera diurna", "city", "day", guidance = listOf("Referencia: ISO 50–400, S 1/250 s; adapta enfoque y exposición a la escena.")),
        rearPhoto("food", "Gastronomía", "food-product", "indoor", "subject-still", guidance = listOf("Referencia: ISO 50–400, S 1/125 s; enfoque cercano si existe.", "Controla reflejos, luz y reproducción natural del color.")),
        rearPhoto("product", "Fotografía de producto", "food-product", "subject-still", "tripod", guidance = listOf("Referencia: ISO 50–200, S 1/125 s; enfoque manual de precisión solo si está disponible.", "Mantén iluminación y encuadre consistentes.")),
        rearPhoto("documents", "Documentos y textos", "food-product", "text", "subject-still", guidance = listOf("Referencia: ISO 50–400, S 1/125 s; prioriza legibilidad, nitidez y exposición uniforme.", "Evita reflejos y perspectiva oblicua.")),
        rearPhoto("silhouettes", "Siluetas", "creative-effects", "backlit", guidance = listOf("Referencia: ISO 50–200, S 1/500 s; mide la luz del fondo si el control lo permite.")),
        rearPhoto("panning", "Barrido fotográfico", "creative-effects", "movement", guidance = listOf("Referencia: ISO 50–200, S 1/30 s; adapta la obturación a la velocidad, distancia y focal.", "El paneo requiere seguimiento manual; no se ejecuta automáticamente.")),
        rearPhoto("fireworks", "Fuegos artificiales", "creative-effects", "night", "tripod", guidance = listOf("Referencia: ISO 50–200, S 2–4 s; verifica exposición máxima y estabilidad.", "No acciona capturas ni secuencias.")),
        rearPhoto("rain-landscape", "Paisajes bajo la lluvia", "weather", "nature", "day", guidance = listOf("Referencia: ISO 100–800, S 1/125 s; adapta obturación al movimiento y luz.", "Protege el dispositivo del agua.")),
        rearPhoto("moon-landscape", "Luna con paisaje", "astro", "night", "landscape", guidance = listOf("Referencia: ISO 50–400; exposición según escena, sin valor universal.", "El cielo, la Luna y el paisaje pueden superar el rango dinámico de una sola toma.")),
    )

    private fun generalVideoAdditions() = listOf(
        rearVideo("video-pets", "Mascotas", "events", "movement", guidance = listOf("Objetivo orientativo: 4K/60 FPS, S 1/250 s; prueba antes de grabar.", "Resolución y FPS disponibles dependen de la cámara nativa.")),
        rearVideo("video-food", "Gastronomía", "food-product", "indoor", guidance = listOf("Objetivo orientativo: 4K/30 FPS, S 1/60 s; adapta iluminación y WB.")),
        rearVideo("video-product", "Presentación de productos", "food-product", "subject-still", guidance = listOf("Objetivo orientativo: 4K/30 FPS, S 1/60 s; estabiliza y mantén iluminación constante.")),
        rearVideo("video-day-portrait", "Retrato diurno", "portrait", "day", guidance = listOf("Objetivo orientativo: 4K/30 FPS, S 1/60 s; enfoque de rostro solo si está disponible.")),
        rearVideo("video-concerts", "Conciertos y espectáculos", "events", "night", guidance = listOf("Objetivo orientativo: 4K/30 FPS, S 1/60 s; verifica luz, ruido y audio.")),
        rearVideo("video-indoor", "Grabación en interiores", "food-product", "indoor", guidance = listOf("Objetivo orientativo: 4K/30 FPS, S 1/60 s; adapta exposición a luz mixta.")),
        rearVideo("video-silhouette", "Siluetas cinematográficas", "creative-effects", "backlit", guidance = listOf("Objetivo orientativo: 4K/24 FPS, S 1/50 s; comprueba exposición del fondo.")),
        rearVideo("video-rain", "Lluvia", "weather", "nature", guidance = listOf("Objetivo orientativo: 4K/60 FPS, S 1/250 s; protege el equipo y comprueba estabilidad.")),
        rearVideo("video-waterfalls", "Cascadas y ríos", "nature", "movement", guidance = listOf("Objetivo orientativo: 4K/60 FPS, S 1/120 s; el desenfoque de movimiento cambia con FPS/obturación.")),
        rearVideo("video-fireworks", "Fuegos artificiales", "creative-effects", "night", guidance = listOf("Objetivo orientativo: 4K/30 FPS, S 1/60 s; evita iniciar grabación desde Pro Presets.")),
    )

    private fun generalTimeLapseAdditions() = listOf(
        rearTimeLapse("tl-shadows", "Movimiento de sombras", "creative-effects", "day", "tripod", suggestion = "10–30 s"),
        rearTimeLapse("tl-construction", "Construcciones y obras", "city", "day", "tripod", suggestion = "1–5 min"),
        rearTimeLapse("tl-crowds", "Multitudes y eventos", "events", "movement", suggestion = "1–3 s"),
        rearTimeLapse("tl-tides", "Movimiento de mareas", "nature", "day", "tripod", suggestion = "10–30 s"),
        rearTimeLapse("tl-waterfalls", "Cascadas y ríos", "nature", "movement", "tripod", suggestion = "1–3 s"),
        rearTimeLapse("tl-rain-window", "Lluvia sobre ventanas", "weather", "rain", suggestion = "1–3 s"),
        rearTimeLapse("tl-night-to-day", "Transición de la noche al día", "nature", "night", "tripod", suggestion = "5–10 s"),
        rearTimeLapse("tl-storms", "Tormentas desde un lugar protegido", "weather", "night", "tripod", suggestion = "2–5 s"),
    )

    private fun frontPhotoProfiles() = listOf(
        frontPhoto("front-selfie-day", "Selfie diurna", "selfie", "day", guidance = "Exposición equilibrada y tonos naturales; conserva ajustes personales."),
        frontPhoto("front-selfie-night", "Selfie nocturna", "selfie", "night", guidance = "Usa modo nocturno solo si lo ofrece la cámara frontal."),
        frontPhoto("front-selfie-indoor", "Selfie en interiores", "selfie", "indoor", guidance = "Adapta WB a la fuente de luz; no presupone control manual."),
        frontPhoto("front-selfie-backlit", "Selfie a contraluz", "selfie", "backlit", guidance = "HDR únicamente si el modo frontal lo ofrece."),
        frontPhoto("front-selfie-group", "Selfie grupal", "selfie", "group", guidance = "Campo amplio y temporizador solo si están disponibles."),
        frontPhoto("front-professional", "Autorretrato profesional", "selfie", "portrait", guidance = "Belleza facial desactivada como recomendación; no altera preferencias sin autorización."),
        frontPhoto("front-travel", "Selfie de viajes", "front-travel", "travel", guidance = "Equilibra sujeto y entorno según el encuadre frontal disponible."),
        frontPhoto("front-landscape", "Selfie con paisaje", "front-travel", "nature", guidance = "Prioriza sujeto y fondo; HDR depende de la cámara nativa."),
        frontPhoto("front-city-night", "Selfie urbana nocturna", "front-travel", "city", "night", guidance = "Adapta la exposición a luces urbanas y movimiento."),
        frontPhoto("front-sunset", "Selfie al atardecer", "front-travel", "sunset", guidance = "Conserva tonos cálidos; WB fijo solo si existe el control."),
        frontPhoto("front-natural", "Retrato natural", "front-content", "portrait", guidance = "Procesamiento facial mínimo como sugerencia, no cambia ajustes personales."),
        frontPhoto("front-cinematic", "Retrato cinematográfico", "front-content", "portrait", guidance = "Estilo de color solo si lo soporta el fabricante."),
        frontPhoto("front-monochrome", "Retrato en blanco y negro", "front-content", "portrait", guidance = "Filtro monocromático solo si existe en la cámara nativa."),
        frontPhoto("front-studio", "Retrato de estudio", "front-content", "portrait", guidance = "Busca exposición y WB estables; no se fuerzan controles no expuestos."),
        frontPhoto("front-bokeh", "Retrato con desenfoque", "front-content", "portrait", guidance = "Requiere un modo retrato frontal compatible; no se simula desenfoque."),
    )

    private fun frontVideoProfiles() = listOf(
        frontVideo("front-video-vlog-day", "Videoblog diurno", "front-vlog", "day", guidance = "Objetivo 4K/30 FPS; adapta resolución/FPS sin perder la intención."),
        frontVideo("front-video-vlog-night", "Videoblog nocturno", "front-vlog", "night", guidance = "Objetivo 4K/24–30 FPS; evita subir FPS si reduce demasiado la luz."),
        frontVideo("front-video-travel", "Videoblog de viajes", "front-vlog", "travel", guidance = "Objetivo 4K/30–60 FPS según estabilización y capacidades."),
        frontVideo("front-video-walk", "Caminata y conversación", "front-vlog", "movement", guidance = "Prioriza estabilización y audio nativos; verifica antes de grabar."),
        frontVideo("front-video-presentation", "Presentación personal", "front-creator", "speech", guidance = "Objetivo 4K/30 FPS; encuadre y tono natural."),
        frontVideo("front-video-interview", "Entrevista frontal", "front-creator", "audio", guidance = "Objetivo 4K/30 FPS; comprueba audio y exposición."),
        frontVideo("front-video-tutorial", "Tutoriales", "front-creator", "speech", guidance = "Objetivo 4K/30 FPS; exposición estable y encuadre fijo."),
        frontVideo("front-video-social", "Redes sociales", "front-creator", "social", guidance = "Objetivo 1080p/4K a 30 FPS; encuadre vertical manual."),
        frontVideo("front-video-teleprompter", "Teleprompter", "front-creator", "teleprompter", guidance = "Usa funciones nativas disponibles; no incorpora teleprompter propio."),
        frontVideo("front-video-cinematic", "Vídeo cinematográfico", "front-creative", "cinematic", guidance = "Objetivo 4K/24 FPS; S 1/50 s solo como referencia manual."),
        frontVideo("front-video-backlit", "Vídeo a contraluz", "front-creative", "backlit", guidance = "HDR compatible solo si lo expone el modo de vídeo frontal."),
        frontVideo("front-video-slow-motion", "Cámara lenta frontal", "front-creative", "slow-motion", type = ProfileCaptureType.SLOW_MOTION, guidance = "Objetivo 1080p/120 FPS; la cámara frontal puede no ofrecer cámara lenta."),
    )

    private fun frontTimeLapseProfiles() = listOf(
        frontTimeLapse("front-tl-study", "Sesión de estudio o trabajo", "front-activities", "5–15 s"),
        frontTimeLapse("front-tl-training", "Entrenamiento físico", "front-activities", "2–5 s"),
        frontTimeLapse("front-tl-crafts", "Proceso creativo y manualidades", "front-activities", "3–10 s"),
        frontTimeLapse("front-tl-selfie-landscape", "Autorretrato con paisaje cambiante", "front-travel", "3–5 s", "landscape"),
        frontTimeLapse("front-tl-preparation", "Preparación personal y transformaciones", "front-activities", "2–5 s"),
    )

    private fun rearPhoto(slug: String, name: String, category: String, vararg tags: String, guidance: List<String>) =
        descriptiveProfile(slug, name, category, ProfileModality.PHOTO, ProfileCaptureType.STILL, *(listOf(category) + tags).toTypedArray(), guidance = guidance,
            preferredCameraFacing = ProfileCameraFacing.REAR, compatibleCameraFacings = setOf(ProfileCameraFacing.REAR))

    private fun rearVideo(slug: String, name: String, category: String, vararg tags: String, guidance: List<String>) =
        descriptiveProfile(slug, name, category, ProfileModality.VIDEO, ProfileCaptureType.STANDARD_VIDEO, *(listOf(category) + tags).toTypedArray(), guidance = guidance,
            preferredCameraFacing = ProfileCameraFacing.REAR, compatibleCameraFacings = setOf(ProfileCameraFacing.REAR))

    private fun rearTimeLapse(
        slug: String,
        name: String,
        category: String,
        vararg tags: String,
        suggestion: String = "Ajusta el intervalo y duración manualmente según escena y cámara nativa.",
    ) =
        descriptiveProfile(slug, name, category, ProfileModality.VIDEO, ProfileCaptureType.TIME_LAPSE, *(listOf(category) + tags).toTypedArray(), suggestion = "Intervalo orientativo: $suggestion; depende de la cámara nativa.",
            preferredCameraFacing = ProfileCameraFacing.REAR, compatibleCameraFacings = setOf(ProfileCameraFacing.REAR))

    private fun frontPhoto(slug: String, name: String, vararg tags: String, guidance: String) =
        descriptiveProfile(slug, name, "general", ProfileModality.PHOTO, ProfileCaptureType.STILL, *tags,
            guidance = listOf(guidance, "Perfil frontal manual/de guía hasta validar controles en la cámara del dispositivo."),
            preferredCameraFacing = ProfileCameraFacing.FRONT, requiredCameraFacing = ProfileCameraFacing.FRONT,
            compatibleCameraFacings = setOf(ProfileCameraFacing.FRONT))

    private fun frontVideo(slug: String, name: String, category: String, vararg tags: String, type: ProfileCaptureType = ProfileCaptureType.STANDARD_VIDEO, guidance: String) =
        descriptiveProfile(slug, name, "general", ProfileModality.VIDEO, type, category, *tags,
            guidance = listOf(guidance, "Objetivo no automatizado; adapta a capacidades frontales expuestas y verificadas."),
            preferredCameraFacing = ProfileCameraFacing.FRONT, requiredCameraFacing = ProfileCameraFacing.FRONT,
            compatibleCameraFacings = setOf(ProfileCameraFacing.FRONT))

    private fun frontTimeLapse(slug: String, name: String, category: String, interval: String, vararg tags: String) =
        descriptiveProfile(slug, name, "general", ProfileModality.VIDEO, ProfileCaptureType.TIME_LAPSE,
            category, "front-camera", "tripod", *tags, suggestion = "Intervalo orientativo: $interval; depende del modo Time-lapse frontal nativo.",
            preferredCameraFacing = ProfileCameraFacing.FRONT, requiredCameraFacing = ProfileCameraFacing.FRONT,
            compatibleCameraFacings = setOf(ProfileCameraFacing.FRONT))

    private fun photo(slug: String, name: String, category: String, vararg tags: String) = descriptiveProfile(
        slug, name, category, ProfileModality.PHOTO, ProfileCaptureType.STILL, *tags,
    )

    private fun macroPhoto(slug: String, name: String, subjectTag: String, guidance: List<String>, vararg tags: String) =
        descriptiveProfile(
            slug, name, "macro", ProfileModality.PHOTO, ProfileCaptureType.STILL,
            *(listOf("macro", subjectTag) + tags).toTypedArray(), guidance = guidance,
        )

    private fun macroVideo(
        slug: String,
        name: String,
        guidance: List<String>,
        vararg tags: String,
        type: ProfileCaptureType = ProfileCaptureType.STANDARD_VIDEO,
    ) = descriptiveProfile(
        slug, name, "macro", ProfileModality.VIDEO, type,
        *(listOf("macro") + tags).toTypedArray(), guidance = guidance,
    )

    private fun video(slug: String, name: String, category: String, vararg tags: String, type: ProfileCaptureType = ProfileCaptureType.STANDARD_VIDEO) =
        descriptiveProfile(slug, name, category, ProfileModality.VIDEO, type, *tags)

    private fun timeLapse(
        slug: String,
        name: String,
        category: String,
        vararg tags: String,
        suggestion: String = "Ajusta manualmente intervalo y duración según la escena; no hay valores verificados para este modo.",
    ) =
        descriptiveProfile(
            slug,
            name,
            when (category) {
                "astro" -> ProfileCategoryIds.ASTROPHOTOGRAPHY
                "nature" -> ProfileCategoryIds.NATURE
                "macro" -> ProfileCategoryIds.MACRO
                else -> ProfileCategoryIds.GENERAL
            },
            ProfileModality.VIDEO, ProfileCaptureType.TIME_LAPSE, *(tags.toList() + category).toTypedArray(), suggestion = suggestion,
        )

    private fun descriptiveProfile(
        slug: String,
        name: String,
        category: String,
        modality: ProfileModality,
        captureType: ProfileCaptureType,
        vararg tags: String,
        suggestion: String? = null,
        guidance: List<String> = listOf("Las sugerencias son orientativas; las opciones dependen del dispositivo y modo."),
        preferredCameraFacing: ProfileCameraFacing = ProfileCameraFacing.ANY,
        requiredCameraFacing: ProfileCameraFacing? = null,
        compatibleCameraFacings: Set<ProfileCameraFacing> = setOf(ProfileCameraFacing.ANY),
    ) = PhotoProfile(
        id = "${ProfileIds.FACTORY_PREFIX}$slug",
        name = name,
        categoryId = when (category) {
            "astro", ProfileCategoryIds.ASTROPHOTOGRAPHY -> ProfileCategoryIds.ASTROPHOTOGRAPHY
            "nature", ProfileCategoryIds.NATURE -> ProfileCategoryIds.NATURE
            "macro", ProfileCategoryIds.MACRO -> ProfileCategoryIds.MACRO
            else -> ProfileCategoryIds.GENERAL
        },
        description = "Perfil descriptivo para $name. No presupone controles ni valores compatibles con la cámara.",
        intent = "Usar como referencia y adaptar manualmente a la escena, el equipo y el modo seleccionado.",
        recommendedConditions = listOf("Verifica la imagen y los controles disponibles antes de capturar."),
        warnings = listOfNotNull(suggestion, "Sin valores de cámara verificados ni automatización para este perfil."),
        tripodRecommendation = null,
        lensRecommendation = null,
        adaptationRules = guidance,
        parameters = emptyList(),
        isFactory = true,
        factoryVersion = 1,
        derivedFromFactoryId = null,
        isFavorite = false,
        sortOrder = 0,
        createdAtEpochMillis = FACTORY_TIMESTAMP,
        updatedAtEpochMillis = FACTORY_TIMESTAMP,
        modality = modality,
        captureType = captureType,
        tags = tags.distinct(),
        preferredCameraFacing = preferredCameraFacing,
        requiredCameraFacing = requiredCameraFacing,
        compatibleCameraFacings = compatibleCameraFacings,
    )

    private fun legacyTags(slug: String): List<String> = when (slug) {
        "full-moon", "crescent-moon", "quarter-moon", "lunar-eclipse", "planets", "stars", "milky-way", "star-trails" -> listOf("astro", "night")
        "day-landscape", "mountains", "waterfalls", "wildlife", "sunrise", "sunset" -> listOf("nature", "day")
        "macro" -> listOf("macro", "detail")
        "night-landscape" -> listOf("nature", "night")
        "day-portrait" -> listOf("portrait", "day")
        "night-portrait" -> listOf("portrait", "night")
        "street" -> listOf("city", "day")
        "architecture" -> listOf("city", "day", "architecture")
        "interiors" -> listOf("city", "interior")
        "sports" -> listOf("movement", "day")
        "light-trails" -> listOf("city", "night", "tripod")
        "long-exposure" -> listOf("specialized", "tripod")
        else -> emptyList()
    }

    private fun preset(
        slug: String,
        name: String,
        categoryId: String,
        description: String,
        intent: String,
        iso: Double,
        shutterSeconds: Double,
        whiteBalance: String,
        focus: String,
        lens: String,
        conditions: String,
        tripod: String?,
        warning: String,
    ): PhotoProfile {
        val parameters = listOf(
            numeric(ProfileParameterKeys.ISO, iso, ProfileParameterUnits.NONE),
            numeric(ProfileParameterKeys.SHUTTER_SPEED, shutterSeconds, ProfileParameterUnits.SECONDS),
            automaticOrChoice(ProfileParameterKeys.WHITE_BALANCE, whiteBalance),
            automaticOrChoice(ProfileParameterKeys.FOCUS_MODE, focus),
            choice(ProfileParameterKeys.LENS, lens),
        )
        return PhotoProfile(
            id = "${ProfileIds.FACTORY_PREFIX}$slug",
            name = name,
            categoryId = categoryId,
            description = description,
            intent = intent,
            recommendedConditions = listOf(conditions),
            warnings = listOf(warning, GENERAL_WARNING),
            tripodRecommendation = tripod,
            lensRecommendation = lens,
            adaptationRules = listOf(
                "Usa estos valores como punto de partida y verifica la lectura en la cámara.",
                "Si la luz no permite el tiempo propuesto, ajusta exposición según el movimiento del sujeto.",
            ),
            parameters = parameters,
            isFactory = true,
            factoryVersion = 1,
            derivedFromFactoryId = null,
            isFavorite = false,
            sortOrder = 0,
            createdAtEpochMillis = FACTORY_TIMESTAMP,
            updatedAtEpochMillis = FACTORY_TIMESTAMP,
        )
    }

    private fun numeric(key: String, value: Double, unit: String) = ProfileParameter(
        key = key,
        state = ParameterState.MANUAL,
        value = ParameterValue.Numeric(value, unit),
    )

    private fun choice(key: String, code: String) = ProfileParameter(
        key = key,
        state = ParameterState.MANUAL,
        value = ParameterValue.Choice(code),
    )

    private fun automaticOrChoice(key: String, code: String) = if (code == "auto") {
        ProfileParameter(key = key, state = ParameterState.AUTO)
    } else {
        choice(key, code)
    }

    private const val FACTORY_TIMESTAMP = 0L
    private const val GENERAL_WARNING = "Valores orientativos: revisa luz, movimiento, límites y resultado antes de capturar."
}
