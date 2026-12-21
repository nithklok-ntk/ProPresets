#!/usr/bin/env python3
"""Generate and normalize V2 catalog artwork through a local ComfyUI API.

The script processes one profile at a time. It can resume safely: a valid,
verified JPEG plus a manifest record is not generated again.
"""
from __future__ import annotations

import argparse
import csv
import hashlib
import json
import os
import re
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

try:
    from PIL import Image, ImageOps
except ImportError as exc:
    raise SystemExit("Pillow is required; use the existing ComfyUI Python environment.") from exc

ROOT = Path(__file__).resolve().parents[1]
CATALOG = ROOT / "app/src/manual/assets/manual-catalog-v2.json"
SOURCE_CSV = ROOT / "docs/manual-catalog-v2/image-production.csv"
OUTPUT = ROOT / "app/src/main/res/drawable-nodpi"
INPUT = ROOT / "profile-photo-input/comfy"
RESULTS = ROOT / "test-results/profile-photos-v2"
MANIFEST = ROOT / "docs/manual-catalog-v2/image-provenance-v2.csv"
MODEL_NAME = "sd_xl_turbo_1.0_fp16.safetensors"
MODEL_LICENSE = "Stability AI Community License Agreement (2024-07-05); output redistribution is owned to the extent permitted by law, with appropriateness determined by distributor"
MODEL_URL = "https://huggingface.co/stabilityai/sdxl-turbo"
NEGATIVE_BASE = "picture frame, framed photo, photo frame, canvas, mat, border, gallery wall, art exhibition, photography studio, film set, production crew, photographer, camera, camera body, DSLR, video camera, camera rig, smartphone, tripod, filming equipment, printed text, words, letters, gibberish, signature, watermark, logo, poster, painting, drawing, illustration, collage, split screen, screenshot, user interface, icons"
SCENE_EN = {
    "factory.video-log": "cinematic documentary footage still of a real coastal city street at dusk, ordinary people walking and cars passing, natural muted colors and soft contrast, realistic high detail across the scene; finished scene only, no camera equipment, no recording studio, no graphics",
    "factory.video-maximum-resolution": "ultra-detailed wide landscape photograph of rugged alpine mountains, textured rock, a clear lake and distant pine forest in crisp daylight, fine natural detail visible from foreground to horizon; finished landscape scene only, no camera equipment",
    "factory.video-macro-general": "extreme close-up macro video still of a vivid green leaf covered in tiny water droplets, delicate veins and natural specular highlights, soft botanical background, realistic optical macro detail; subject fills the frame, no camera equipment",
    "factory.video-macro-cinematic": "cinematic macro video still of a small bee gathering pollen from a rich purple flower, shallow depth of field, dramatic but natural side light, fine pollen detail and gentle bokeh; finished subject scene only, no camera equipment",
    "factory.video-macro-extreme": "extreme magnification macro photograph of a jumping spider's iridescent compound eyes and fine facial hairs, every tiny detail sharply resolved, soft natural background; the biological subject fills the frame, no camera equipment",
    "factory.video-macro-slow-motion": "high-speed macro video still of a clear water droplet striking a red flower petal, delicate splash crown and suspended tiny droplets, crisp frozen motion, realistic natural color; finished subject scene only, no camera equipment",
    "factory.exp-documental-de-viaje-standard-video-rear": "documentary travel film still of a lone hiker walking along a dramatic coastal trail above turquoise ocean cliffs, expansive real landscape, candid observational composition and natural daylight; finished travel scene only, no camera equipment or crew",
    "factory.exp-motocicleta-en-paisaje-montanoso-still-rear": "one black Royal Enfield Himalayan 411 adventure motorcycle parked on a mountain overlook above a dramatic alpine valley, full motorcycle visible in natural morning light, no extra motorcycles, no readable brand text",
    "factory.exp-motocicleta-en-bosque-still-rear": "one black Royal Enfield Himalayan 411 adventure motorcycle riding along a quiet forest track, tall green trees and dappled sunlight, full motorcycle visible, no extra motorcycles, no readable brand text",
    "factory.exp-motocicleta-en-carretera-panoramica-still-rear": "one black Royal Enfield Himalayan 411 adventure motorcycle riding on a sweeping mountain road with a broad scenic valley, dynamic but safe perspective, no extra motorcycles, no readable brand text",
    "factory.exp-motocicleta-en-ciudad-diurna-still-rear": "one black Royal Enfield Himalayan 411 adventure motorcycle parked on a calm city street in daylight, full bike and urban architecture visible, no extra motorcycles, no readable brand text",
    "factory.exp-motocicleta-editorial-urbana-still-rear": "editorial photograph of one black Royal Enfield Himalayan 411 adventure motorcycle parked beside elegant old urban architecture, refined composition, full bike visible, no extra motorcycles, no readable brand text",
    "factory.exp-motocicleta-en-ciudad-nocturna-still-rear": "one black Royal Enfield Himalayan 411 adventure motorcycle moving through a softly lit city street at night, warm streetlights and wet pavement, no extra motorcycles, no readable brand text",
    "factory.exp-motocicleta-con-reflejos-nocturnos-still-rear": "one black Royal Enfield Himalayan 411 adventure motorcycle parked on rain-wet asphalt at night with city lights reflected around it, full motorcycle visible, no extra motorcycles, no readable brand text",
    "factory.exp-motocicleta-al-amanecer-still-rear": "one black Royal Enfield Himalayan 411 adventure motorcycle parked on an open ridge at sunrise, warm sun just rising over distant mountains, full bike visible, no extra motorcycles, no readable brand text",
    "factory.exp-motocicleta-al-atardecer-still-rear": "one black Royal Enfield Himalayan 411 adventure motorcycle silhouetted against a dramatic golden sunset on an open road, full bike visible, no extra motorcycles, no readable brand text",
    "factory.exp-motocicleta-en-hora-azul-still-rear": "one black Royal Enfield Himalayan 411 adventure motorcycle parked on a quiet blue-hour city street, cool twilight sky and warm shop windows, no extra motorcycles, no readable signs or brand text",
    "factory.exp-motocicleta-con-cielo-estrellado-still-rear": "one black Royal Enfield Himalayan 411 adventure motorcycle parked beneath a clear star-filled night sky on a remote mountain road, full bike visible, no extra motorcycles, no readable brand text",
    "factory.exp-motocicleta-en-silueta-still-rear": "silhouette of one black Royal Enfield Himalayan 411 adventure motorcycle and rider on a ridge at sunset, strong clean outline against orange sky, no extra motorcycles, no readable brand text",
    "factory.exp-motocicleta-en-movimiento-congelado-still-rear": "one black Royal Enfield Himalayan 411 adventure motorcycle riding on an open road, rider and bike frozen sharply in motion, natural daylight, no extra motorcycles, no readable brand text",
    "factory.exp-barrido-de-motocicleta-still-rear": "one black Royal Enfield Himalayan 411 adventure motorcycle moving fast along a road, motorcycle sharp and background streaking horizontally with panning motion blur, no extra motorcycles, no readable brand text",
    "factory.exp-motocicleta-estacionada-con-paisaje-cambiante-time-lapse-rear": "one black Royal Enfield Himalayan 411 adventure motorcycle parked motionless alone on a mountain overlook, the sky above transitions from golden sunset to deep starry night while the motorcycle remains sharp and fixed, no extra motorcycles, no building, no readable text",
    "factory.exp-detalles-del-motor-still-rear": "extreme close-up of the black Royal Enfield Himalayan 411 single-cylinder motorcycle engine and metal cooling fins, crisp mechanical detail and natural workshop light, no full motorcycle, no readable text",
    "factory.exp-detalles-de-instrumentacion-still-rear": "close-up view from the rider position of a Royal Enfield Himalayan 411 motorcycle instrument cluster, round analog speedometer and simple handlebar controls in focus, no person, no readable text",
    "factory.exp-detalles-cinematograficos-de-motocicleta-standard-video-rear": "cinematic finished video still of one black Royal Enfield Himalayan 411 adventure motorcycle on a mountain road at golden hour, dramatic natural light, full motorcycle visible, no crew, no extra bikes, no readable text",
    "factory.exp-presentacion-cinematografica-de-motocicleta-standard-video-rear": "cinematic finished video still of one black Royal Enfield Himalayan 411 adventure motorcycle riding past historic stone architecture at sunset, full bike visible, no crew, no extra bikes, no readable text",
    "factory.exp-recorrido-pov-en-motocicleta-standard-video-rear": "first-person riding view from a black Royal Enfield Himalayan 411 along a scenic empty mountain road, only one motorcycle cockpit visible in foreground, sweeping valley ahead, no other riders, no equipment",
    "factory.exp-recorrido-off-road-en-motocicleta-standard-video-rear": "one black Royal Enfield Himalayan 411 adventure motorcycle crossing a dusty single-track trail through rugged hills, one rider, full motorcycle visible, no extra bikes, no crew, no readable text",
    "factory.exp-ruta-en-motocicleta-hyperlapse-time-lapse-rear": "one black Royal Enfield Himalayan 411 adventure motorcycle traveling alone on a winding mountain road, wide landscape with natural motion blur along the road, no extra bikes, no crew, no readable text",
    "factory.exp-salpicaduras-de-barro-de-motocicleta-slow-motion-rear": "one black Royal Enfield Himalayan 411 adventure motorcycle splashing through a shallow muddy trail, individual droplets frozen sharply in midair, one rider, no extra bikes, no camera crew, no readable text",
    "factory.exp-paso-de-motocicleta-en-camara-lenta-slow-motion-rear": "one black Royal Enfield Himalayan 411 adventure motorcycle passing through a dusty mountain trail, dust particles suspended sharply in sunlight, one rider, no extra bikes, no camera crew, no readable text",
    "factory.exp-selfie-con-motocicleta-still-front": "finished front-facing portrait of one smiling adult motorcyclist standing beside a black Royal Enfield Himalayan 411 adventure motorcycle on a mountain overlook, face and bike both visible, no phone or camera",
    "factory.exp-selfie-con-casco-de-motociclista-still-front": "finished portrait of one adult motorcyclist wearing a black riding helmet beside a black Royal Enfield Himalayan 411 adventure motorcycle, face visible through open visor, no phone or camera",
    "factory.exp-vlog-de-motocicleta-en-parada-standard-video-front": "finished vlog portrait frame of one adult motorcyclist stopped beside a black Royal Enfield Himalayan 411 adventure motorcycle on a scenic overlook, rider speaking naturally, full bike visible, no phone, camera, or crew",
    "factory.motorcycle-photography": "photorealistic editorial photograph of one black Royal Enfield Himalayan 411 adventure motorcycle parked on a dramatic mountain road, full bike clearly visible, no rider, no extra bikes, no readable brand text",
    "factory.video-day-motorcycle": "finished daylight action photograph of one black Royal Enfield Himalayan 411 adventure motorcycle riding along an open mountain road, full motorcycle visible, no extra bikes, no camera gear, no readable text",
    "factory.video-night-motorcycle": "finished night photograph of one black Royal Enfield Himalayan 411 adventure motorcycle on a quiet wet city street, warm reflections and full bike visible, no extra bikes, no camera gear, no readable text",
    "factory.exp-mascota-con-iluminacion-tenue-still-rear": "a black-coated dog sitting quietly in a dimly lit living room at night, softly illuminated eyes and fur against a deep natural background, no cameras, studio lights, or people",
    "factory.exp-interaccion-con-mascota-frente-a-camara-standard-video-front": "a happy golden retriever sitting beside its smiling owner in a comfortable home, both looking toward the viewer, natural candid interaction, no phones, cameras, tripods, or crew",
    "factory.exp-detalles-de-pelaje-still-rear": "extreme macro photograph of fine golden dog fur strands with warm side lighting, individual hairs and soft texture filling the frame, no cameras or equipment",
    "factory.exp-componentes-electronicos-still-rear": "extreme macro photograph of a clean green electronic circuit board with tiny components and copper traces in sharp focus, realistic neutral light, no cameras, screens, or text",
    "factory.exp-prismas-y-refraccion-still-rear": "a clear glass prism on a dark tabletop refracting a vivid clean rainbow of light across the surface, minimalist still life, no camera or equipment",
    "factory.exp-hongos-still-rear": "a cluster of small wild mushrooms growing among moss and damp leaves on a forest floor, soft natural morning light and shallow depth of field, no people or equipment",
    "factory.exp-telaranas-con-rocio-still-rear": "an intricate spider web covered in sparkling morning dew drops between green leaves, extreme macro detail, soft natural background, no people or equipment",
    "factory.quarter-moon": "astrophotograph of the complete circular Moon disk, entirely visible and centered, first-quarter half moon with exactly 50 percent of the disk illuminated: the right half lit by sunlight and the left half in deep shadow, a straight terminator exactly dividing the circular disk into equal halves, detailed real lunar craters and maria on the bright half, deep black space; not a crescent, not gibbous, not full, no Earth landscape, trees, buildings, people, or clouds",
    "factory.full-moon": "a single full Moon, sharply detailed grey lunar disk with visible craters, centered against deep black space; no Earth landscape, trees, buildings, or people",
    "factory.crescent-moon": "a thin crescent Moon, sharply detailed grey lunar surface on the illuminated crescent, isolated against deep black space; no Earth landscape, trees, buildings, or people",
    "factory.lunar-eclipse": "a reddish lunar eclipse with the Moon as the clear central subject against deep black space; no Earth landscape, buildings, or people",
    "factory.planets": "a realistic telescopic view of planets as distinct small celestial disks against deep black space; no Earth landscape, buildings, or people",
    "factory.night-landscape": "a real night landscape photograph from a hill overlooking a distant city, dark rolling hills beneath a deep blue starry sky, scattered warm city lights far below, wide unobstructed view, natural camera exposure, full-bleed unframed photograph",
    "factory.night-portrait": "a natural close portrait photograph of one adult woman outdoors at night, head and shoulders clearly visible, looking toward the camera, soft warm light on the face, dark city background with small distant lights softly out of focus, full-bleed unframed camera photograph",
    "factory.street": "a documentary photograph of a quiet old European city street in daylight, stone buildings and a few pedestrians walking away in the distance, realistic perspective, full-bleed unframed camera photograph, no signs or shop lettering",
    "factory.neon-lights": "a photorealistic night city scene with vivid blue, magenta and cyan neon tubes reflected on wet pavement, modern building facades without shop signs or lettering, no people close to camera, full-bleed photograph",
    "factory.backlit-portrait": "a photographic portrait of a person in profile at sunset, warm bright sun behind the head and shoulders, softly glowing hair edge, face in gentle shadow with preserved detail, natural realistic exposure, full-bleed photograph",
    "factory.travel-photography": "a travel photograph of a dramatic coastal mountain village at golden hour, layered hills and sea, a few tiny distant travelers for scale, no cameras or photography equipment visible, natural realistic colors, full-bleed photograph",
    "factory.macro-textures": "an extreme close-up macro photograph of richly detailed natural textures on a fern leaf and tree bark, shallow depth of field, tiny surface structures in sharp focus, no camera equipment, full-bleed photograph",
    "factory.macro-extreme": "an extreme macro photograph of a small iridescent beetle eye and fine facial hairs, lifelike anatomy, microscopic surface detail, shallow depth of field, no camera equipment, full-bleed photograph",
    "factory.planetary-conjunction": "an astrophotograph of two distinct bright planets appearing very close together above a low dark horizon at twilight, clearly separated small celestial disks, sparse stars, realistic natural sky, no moon, no other large planets",
    "factory.video-lunar-eclipse": "a realistic telescopic photograph of a total lunar eclipse: complete circular Moon disk visible, visibly reddish copper lunar surface against deep black space, no glowing halo, no sun, no Earth landscape",
    "factory.video-planetary-conjunction": "an astrophotograph of two distinct bright planets close together in the evening sky above a low dark horizon, small separate celestial disks, realistic dark blue twilight, no moon, no extra planets",
    "factory.video-planets": "a realistic telescopic astrophotograph of Jupiter with subtle cloud bands and its four small Galilean moons, black space, natural scale and color, one main planet, no landscape",
    "factory.video-bright-stars": "a realistic wide-field astrophotograph of a dense star field in a deep black night sky, many distinct sharp bright stars, no buildings, no text, natural star colors",
    "factory.video-nature": "a documentary photograph of a lush green forest valley with a clear river winding through it, natural morning light, realistic foliage and water, no people or equipment",
    "factory.video-sunrise-sunset": "a vivid but natural photograph of a golden sunset sinking over a calm ocean horizon, layered orange clouds reflected on water, no people or equipment",
    "factory.video-wildlife": "a natural documentary photograph of a red deer standing in a misty forest clearing at dawn, full animal visible, realistic fur and environment, no camera equipment or people",
    "factory.video-day-city": "a realistic daytime street-level photograph of a lively historic city square with pedestrians and buildings, natural light, no legible signs or camera equipment",
    "factory.video-night-city": "a realistic night photograph of a city avenue with warm building lights and moving traffic, natural long-exposure trails, no screens, billboards, or camera equipment",
    "factory.video-night-portrait": "an intimate photorealistic head-and-shoulders portrait of one adult woman outdoors at night, her face clearly visible and softly lit, looking straight ahead, hands empty and outside the frame, distant lights softly blurred, no objects in the scene",
    "factory.video-day-architecture": "a documentary photograph of a striking modern glass-and-stone building in daylight, full facade and clean architectural lines visible, no camera equipment",
    "factory.video-night-architecture": "a documentary photograph of a historic stone building illuminated at blue hour, detailed facade against a dark evening sky, no camera equipment",
    "factory.video-blue-hour": "a realistic blue-hour photograph of a quiet urban street just after sunset, cobalt sky, warm windows and wet pavement reflections, no camera equipment",
    "factory.video-interviews": "a documentary photograph of two adults seated face to face in a quiet indoor interview, natural expressions, soft window light, medium shot, no cameras or equipment visible",
    "factory.video-social-media": "a candid photograph of a young adult recording a short social video on a phone held at arm's length in a bright home studio, natural expression, simple background, no screen collage or text",
    "factory.video-travel": "a realistic travel photograph of a coastal mountain town overlooking turquoise water at sunset, winding street and distant boats, no cameras or photography equipment in frame",
    "factory.video-day-motorcycle": "a dynamic realistic photograph of one motorcycle riding along a sunlit open mountain road, safe distance, natural motion, no camera equipment",
    "factory.video-night-motorcycle": "a realistic night photograph of a motorcycle traveling through a softly illuminated city street, headlight reflections on asphalt, no camera equipment",
    "factory.video-day-walk": "a documentary photograph of a person walking along a peaceful tree-lined urban sidewalk in soft morning light, natural candid scene, no filming equipment",
    "factory.video-night-walk": "a documentary photograph of two people walking along a warmly lit city sidewalk at night, natural candid motion and soft streetlight, no filming equipment",
    "factory.video-sports-action": "a realistic sports photograph capturing a baseball player swinging at a pitch on a sunlit field, action frozen sharply, natural colors, no camera equipment",
    "factory.video-slow-motion": "a photorealistic high-speed sports action photograph of a gymnast suspended in midair during a powerful leap, hair and clothing sharply frozen, dynamic pose, clean indoor arena background, no photographers, cameras, tripods, or filming equipment",
    "factory.tl-starry-sky": "a finished landscape astrophotograph of countless crisp stars across a clear black night sky above a simple dark natural horizon, star trails subtly visible, sky fills most of the composition, no observatory, no building, no telescope, no equipment, no people",
    "factory.tl-starry-landscape": "a finished wide astrophotograph of the Milky Way arching over a natural desert mountain landscape at night, uninterrupted sky and horizon, clear detailed stars, no rectangular structures, no observatory, no telescope, no equipment, no people",
    "factory.tl-sunrise": "a finished time-lapse-style landscape photograph of a brilliant sunrise appearing over a calm ocean horizon, layered glowing clouds and reflected light, no people, silhouettes, camera, tripod, or equipment",
    "factory.tl-day-night-transition": "a finished cityscape at the transition from blue-hour dusk into night, same skyline with deepening blue sky and warm windows and streetlights beginning to glow, no people, cameras, tripods, or film crew",
    "factory.indoor-portrait": "a natural indoor portrait photograph of one adult person sitting beside a softly lit window, relaxed expression, simple home interior, face clearly visible, no cameras, tripods, studio, or film crew",
    "factory.product": "a polished editorial product photograph of a beautifully crafted analog wristwatch on dark textured stone, dramatic soft studio lighting, product alone as the clear subject, no camera equipment, no lettering, no logos",
    "factory.documents": "a clean documentary photograph of an open notebook and printed pages on a wooden desk, pages contain only soft unreadable marks, natural window light, no camera, no electronics, no readable text",
    "factory.panning": "a dynamic sports photograph of a single cyclist racing along a road, cyclist sharp while the background streaks horizontally with panning motion blur, no photographer, camera, tripod, or equipment",
    "factory.rain-landscape": "a natural landscape photograph in steady rain, green forested hills and a misty valley under soft grey clouds, visible falling rain and wet foliage, no artificial rectangles, no buildings, no people, no equipment",
    "factory.rain-urban": "a rain-slicked urban street at night with colorful reflections on wet pavement, anonymous brick and stone facades with blank dark storefront windows, natural traffic lights in the distance, no signs, no words, no letters, no logos",
    "factory.video-product": "a polished cinematic product video still of a single elegant glass perfume bottle on a reflective dark surface, soft controlled studio light and subtle highlights, no camera equipment, no lettering or logos",
    "factory.video-day-portrait": "a cinematic natural-light video portrait still of one adult woman outdoors in a sunlit garden, head and shoulders, gentle expression, soft green background, no camera equipment, no studio",
    "factory.video-indoor": "a cinematic video still of a warmly lit modern living room with a family talking naturally near a window, candid medium-wide composition, no filming equipment, cameras, or tripods",
    "factory.video-silhouette": "a cinematic wide photograph of two dancers in expressive poses silhouetted against a large glowing orange sunset, simple dark foreground and open sky, no camera equipment, tripods, or film crew",
    "factory.video-rain-slow-motion": "a detailed high-speed photograph of a raindrop striking a shallow puddle, crown-shaped water splash and suspended droplets frozen sharply, dark rainy garden background, no people, cameras, tripods, or equipment",
    "factory.video-fog": "a quiet foggy forest landscape with tall pine trees fading into layers of pale mist, soft natural dawn light, no people, cameras, tripods, or equipment",
    "factory.video-interview-noisy": "a documentary portrait of two adults having a lively conversation across a cafe table, animated natural expressions, softly blurred warm interior, no cameras, microphones, tripods, or production crew",
    "factory.exp-fotografia-gotica-still-rear": "a dramatic gothic architectural photograph of a solitary figure beneath towering medieval cathedral arches, deep shadows and cool stone detail, full scene with no frame or display",
    "factory.exp-dark-moody-still-rear": "a dark moody still-life photograph of a single deep red rose on black velvet, controlled low light, rich shadow detail, no frame, no display, no camera",
    "factory.exp-low-key-still-rear": "a low-key portrait photograph of one adult man with one side of his face softly illuminated against a nearly black background, deep shadows and visible facial detail, no frame or equipment",
    "factory.exp-high-key-still-rear": "a high-key bright white still-life photograph of fresh white flowers against a seamless luminous white background, soft delicate shadows, no frame or equipment",
    "factory.exp-estetica-vintage-still-rear": "a nostalgic vintage-style photograph of an old red bicycle leaning beside a sunlit brick wall, warm faded film colors and subtle grain, no frame or photography equipment",
    "factory.exp-estetica-analogica-still-rear": "a natural 35mm analog-film style portrait of a young woman in a sunlit garden, authentic fine film grain and muted colors, unframed full-bleed photograph, no equipment",
    "factory.exp-fotografia-monocromatica-still-rear": "a timeless black-and-white portrait of an elderly woman by a window, expressive face, rich tonal range and fine detail, full-bleed unframed image, no camera or equipment",
    "factory.exp-minimalismo-still-rear": "a minimalist photograph of one pale ceramic vase on a clean white table in a nearly empty bright room, generous negative space, no frames, gallery, or equipment",
    "factory.exp-simetria-still-rear": "a perfectly symmetrical photograph of a modern white arched hallway viewed straight down its center, repeating geometric lines and soft daylight, no frames, gallery, or equipment",
    "factory.exp-fotografia-abstracta-still-rear": "an abstract macro photograph of translucent blue and amber glass forms with soft reflections and flowing color, full-bleed image with no frame or equipment",
    "factory.exp-pintura-con-luz-still-rear": "a long-exposure light-painting photograph of vivid blue and red light trails arcing through a dark open landscape, clean luminous curves, no person, device, or equipment",
    "factory.exp-cinematografia-noir-standard-video-rear": "a cinematic black-and-white film still of a lone detective walking through a rain-soaked city alley at night, dramatic shadows and street reflections, no camera, crew, or signs",
    "factory.exp-cinematografia-de-neon-standard-video-rear": "a cinematic close view of cyan and magenta neon light tubes reflected across wet black pavement and a plain dark wall, abstract glowing color with no storefront, sign, billboard, symbol, letter, or writing",
    "factory.exp-transiciones-de-iluminacion-time-lapse-rear": "a finished cityscape at blue hour with the last warm sunset glow fading behind buildings as streetlights and windows begin to glow, natural transition, no people or equipment",
    "factory.exp-autorretrato-gotico-still-front": "a finished moody portrait of one adult woman standing beneath gothic stone arches, expressive face, deep cinematic shadows, no frame, mirror, phone, or camera",
    "factory.exp-autorretrato-dark-moody-still-front": "a finished dark moody portrait of one adult man against a deep black background, soft side light revealing his face and eyes, no frame, mirror, phone, or camera",
    "factory.exp-autorretrato-low-key-still-front": "a finished low-key close portrait of one adult woman with half her face softly lit against black, rich detail in shadows, no frame, mirror, phone, or camera",
    "factory.exp-autorretrato-con-neon-still-front": "a finished close portrait of one adult man softly lit by cyan and magenta neon reflections, dark urban background, face clearly visible, no phone, camera, frame, or text",
    "factory.exp-atletismo-still-rear": "a documentary sports photograph of one adult runner sprinting on a track in early morning light, full stride and focused expression, no cameras or crew",
    "factory.exp-autorretrato-high-key-still-front": "a finished high-key front-facing portrait of one adult woman against a clean bright white background, soft even light, natural expression, no phone or camera",
    "factory.exp-autorretrato-vintage-still-front": "a finished vintage film-style portrait of one adult man with warm faded colors and subtle analog grain, natural window light, no phone or camera",
    "factory.exp-cafe-y-bebidas-still-rear": "a close editorial photograph of a ceramic cappuccino cup with delicate latte art on a cafe table, warm natural window light, no logos or text",
    "factory.exp-ciclismo-still-rear": "a dynamic sports photograph of one cyclist riding along a scenic mountain road, full bicycle visible and background softly blurred, no cameras or crew",
    "factory.exp-computador-con-iluminacion-rgb-still-rear": "a clean editorial photograph of a modern desktop PC tower with tasteful cyan and violet RGB lighting visible through its glass side panel, dark uncluttered desk, no labels or text",
    "factory.exp-ensamblaje-y-reparacion-time-lapse-rear": "a documentary close photograph of hands carefully repairing a small mechanical radio on a wooden workbench, organized tools, warm practical light, no camera or filming gear",
    "factory.exp-estacion-de-trabajo-still-rear": "a tidy modern home workstation with monitor, keyboard, notebook and desk lamp, natural daylight, clean composition, no visible text or camera equipment",
    "factory.exp-expresiones-faciales-en-camara-lenta-slow-motion-front": "a close portrait of one adult woman laughing with joy, face sharply captured with expressive movement in hair, soft neutral background, no device or crew",
    "factory.exp-figuras-y-miniaturas-still-rear": "a richly detailed tabletop miniature scene with small painted fantasy figurines among tiny trees and stone ruins, shallow depth of field, no camera or hands",
    "factory.exp-impresion-3d-time-lapse-rear": "a compact 3D printer actively building a small detailed object layer by layer on its print bed, clean workshop background, no camera or filming equipment, no readable text",
    "factory.exp-instrumentos-musicales-still-rear": "an elegant still-life photograph of a wooden acoustic guitar resting beside a piano in a softly lit music room, no people, logos, or text",
    "factory.exp-movimiento-de-cabello-slow-motion-front": "a close portrait of one adult woman turning as her long hair flows dramatically through a gentle breeze, individual strands sharply visible, natural background, no device or crew",
    "factory.exp-patinaje-still-rear": "a sports photograph of one figure skater performing a graceful spin on a bright ice rink, frozen motion and ice crystals, no cameras or crew",
    "factory.exp-pintura-artistica-time-lapse-rear": "an expressive painting in progress on a canvas on an easel, vivid brushstrokes and warm art-studio daylight, no painter, camera, or filming gear",
    "factory.exp-preparacion-de-alimentos-standard-video-rear": "a documentary food photograph of a chef's hands preparing colorful fresh vegetables on a clean wooden kitchen counter, ingredients clearly visible, no camera or crew",
    "factory.exp-presentacion-con-iluminacion-rgb-standard-video-front": "a finished centered portrait of a confident young adult woman speaking to an audience, face and shoulders clearly visible, soft cyan and violet light on a plain dark background, hands empty, no phone, screen, camera, or text",
    "factory.exp-relojes-still-rear": "a premium macro product photograph of a classic stainless steel analog wristwatch with a perfectly plain black dial, two simple white hands and minimal unnumbered tick marks, resting on dark textured stone, no letters, numbers or logos",
    "factory.exp-restauracion-de-objetos-time-lapse-rear": "a beautifully restored antique wooden chair with polished grain and renewed upholstery in a warm workshop, finished object centered, no people or camera equipment",
    "factory.exp-salto-deportivo-en-camara-lenta-slow-motion-rear": "a high-speed sports photograph of one basketball player leaping toward the hoop, body and ball sharply frozen in midair, dramatic arena lights, no cameras or crew",
    "factory.exp-tutorial-de-tecnologia-standard-video-front": "a friendly adult woman explaining a small electronic device at a bright desk, hands and device clearly visible, simple background, no camera, phone, or production crew",
    "factory.exp-vapor-de-alimentos-still-rear": "a steaming bowl of freshly cooked ramen with visible curling wisps of steam, appetizing close-up and warm natural light, no lettering or equipment",
    "factory.exp-vertido-de-cafe-en-camara-lenta-slow-motion-rear": "a high-speed close-up photograph of hot coffee pouring in a smooth dark stream into a white ceramic cup, tiny droplets suspended sharply, no hands or equipment",
    "factory.front-selfie-day": "the finished front-camera selfie portrait of one smiling young adult woman outdoors in soft daylight, face and shoulders close to the lens, natural relaxed expression, leafy background, no phone or camera visible",
    "factory.front-selfie-night": "the finished front-camera selfie portrait of one young adult man at night with colorful city lights softly blurred behind him, face evenly lit and clearly visible, no phone or camera visible",
    "factory.front-selfie-indoor": "the finished front-camera selfie portrait of one adult woman indoors near a window, face and shoulders, soft natural home light and simple interior background, no phone or camera visible",
    "factory.front-selfie-backlit": "the finished backlit front-camera portrait of one smiling young woman at golden hour, warm sunlight glowing behind her hair while her face remains clearly exposed, no phone or camera visible",
    "factory.front-selfie-group": "the finished wide-angle group selfie portrait of five diverse adult friends close together outdoors, all faces clearly visible and smiling toward the lens, no phone or camera visible",
    "factory.front-professional": "a polished professional headshot portrait of one adult woman in business attire, looking toward the lens, clean softly lit neutral studio background, no cameras, lenses, tripods, or photographer",
    "factory.front-travel": "a finished travel selfie portrait of one adult hiker smiling in the foreground with dramatic coastal mountains and ocean behind, natural daylight, no phone or camera visible",
    "factory.front-landscape": "a finished wide-angle landscape selfie portrait of one adult traveler in the foreground with an expansive green mountain valley behind, natural daylight, no phone or camera visible",
    "factory.front-city-night": "a finished nighttime selfie portrait of one adult man in the foreground against a lively city street with colorful bokeh lights, natural skin tones and sharp face, no phone or camera visible",
    "factory.front-sunset": "a finished sunset selfie portrait of two adult friends with warm orange sky and sunlit clouds behind them, faces clearly visible and naturally exposed, no phone or camera visible",
    "factory.front-natural": "a natural candid front-camera portrait of one older adult man in a park, kind expression, face sharply focused, soft green foliage in background, no frame, mirror, phone, or camera",
    "factory.front-cinematic": "a cinematic close-up portrait of one weathered adult man looking thoughtfully toward the lens, dramatic soft side light and dark neutral background, no camera equipment or photographer",
    "factory.front-studio": "a finished clean professional studio headshot of one adult woman smiling gently against a seamless soft grey background, flattering even light, no cameras, tripods, lights, or crew",
    "factory.front-bokeh": "a natural finished close portrait of a thoughtful adult man with warm circular city lights softly blurred behind him, face sharply focused, no device or photographer",
    "factory.front-video-vlog-day": "a natural close portrait of a cheerful adult woman outdoors on a sunny coastal walk, expressive face and sea scenery, no device or photographer",
    "factory.front-video-vlog-night": "a natural portrait of a young adult man at night with colorful city lights behind him, face clearly visible, no device or photographer",
    "factory.front-video-travel": "a smiling adult traveler walking along a beautiful old-town street at golden hour, expressive face with historic architecture behind, no device or photographer",
    "factory.front-video-walk": "a finished candid video frame of two friends walking and talking along a tree-lined city street, natural expressions and evening light, no cameras, phones, microphones, or crew",
    "factory.front-video-presentation": "a confident woman presenter speaking to a small audience in a bright lecture room, attentive listeners, simple natural scene, no equipment or screens",
    "factory.front-video-interview": "two adults seated face-to-face in conversation beside a window, natural expressions, simple documentary portrait, no equipment or crew",
    "factory.front-video-tutorial": "a finished cooking tutorial frame showing a smiling home chef preparing fresh vegetables in a bright kitchen, hands and ingredients visible, no camera, phone, lights, or crew",
    "factory.front-video-social": "a finished social-video portrait frame of two young adult creators smiling and speaking to viewers in a colorful home studio, natural faces and simple background, no phones, cameras, or crew",
    "factory.front-video-teleprompter": "a composed adult woman portrait, speaking naturally with eyes toward the viewer, simple softly lit background, face centered and relaxed, no text or equipment",
    "factory.front-video-cinematic": "a lone traveler looking across a dramatic misty mountain valley at dusk, expressive composition and film-like natural light, no equipment or crew",
    "factory.front-video-backlit": "a natural backlit portrait of a young adult woman at sunset, bright warm rim light around her hair and face still clearly exposed, no device or photographer",
    "factory.front-video-slow-motion": "a finished high-speed video frame of a football player leaping to catch a ball, body and ball sharply frozen in midair, dramatic stadium lights, no cameras or crew",
    "factory.front-tl-study": "a finished overhead photograph of a calm study desk with an open notebook, books, and a cup of tea in morning window light, no readable text, no camera equipment or people",
    "factory.front-tl-training": "a finished dynamic sports photograph of an athlete running on a forest trail at dawn, natural motion and changing morning light, no filming equipment or crew",
    "factory.front-tl-crafts": "a finished close documentary photograph of an artisan shaping a clay bowl by hand at a wooden workbench, warm natural workshop light, no cameras or crew",
    "factory.front-tl-selfie-landscape": "a finished wide landscape selfie portrait of one smiling adult traveler with an expansive mountain valley and lake behind, face visible, no phone or camera visible",
    "factory.front-tl-preparation": "a finished photograph of a beautifully prepared art studio table with brushes, paints, paper, and supplies arranged in warm daylight, no cameras, tripods, or crew",
    "factory.video-cinematic": "a cinematic documentary still of a lone traveler crossing a dramatic desert landscape at golden hour, expressive natural light and realistic detail, no camera equipment",
    "factory.video-cinematic-night": "a cinematic documentary still of a rain-soaked city street at night with warm window light and reflections, realistic film-like color, no cameras or production equipment",
}
SCENE_RULES = [
    ("quarter-moon", SCENE_EN["factory.quarter-moon"]),
    ("full-moon", SCENE_EN["factory.full-moon"]),
    ("crescent-moon", SCENE_EN["factory.crescent-moon"]),
    ("lunar-eclipse", SCENE_EN["factory.lunar-eclipse"]),
    ("video-planetary-conjunction", SCENE_EN["factory.video-planetary-conjunction"]),
    ("planetary-conjunction", SCENE_EN["factory.planetary-conjunction"]),
    ("video-bright-stars", SCENE_EN["factory.video-bright-stars"]),
    ("bright-stars", SCENE_EN["factory.video-bright-stars"]),
    ("video-planets", SCENE_EN["factory.video-planets"]),
    ("video-lunar-eclipse", SCENE_EN["factory.video-lunar-eclipse"]),
    ("night-portrait", SCENE_EN["factory.night-portrait"]),
    ("night-landscape", SCENE_EN["factory.night-landscape"]),
]


def request_json(url: str, payload: dict[str, Any] | None = None, timeout: int = 30) -> Any:
    data = None if payload is None else json.dumps(payload).encode("utf-8")
    req = urllib.request.Request(url, data=data, headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=timeout) as response:
        return json.loads(response.read().decode("utf-8"))


def post_json(url: str, payload: dict[str, Any], timeout: int = 30) -> None:
    request = urllib.request.Request(url, data=json.dumps(payload).encode("utf-8"), headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(request, timeout=timeout) as response:
        response.read()


def wait_server(base: str, seconds: int = 240) -> bool:
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        try:
            request_json(base.rstrip("/") + "/system_stats", timeout=3)
            return True
        except (OSError, urllib.error.URLError, ValueError):
            time.sleep(2)
    return False


def safe_name(profile_id: str) -> str:
    return "profile_" + re.sub(r"[^a-z0-9]+", "_", profile_id.lower()).strip("_")


def file_sha(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def dhash(path: Path) -> int:
    with Image.open(path) as image:
        image = ImageOps.grayscale(image).resize((9, 8), Image.Resampling.LANCZOS)
        pixels = list(image.tobytes())
    bits = 0
    for y in range(8):
        for x in range(8):
            bits = (bits << 1) | int(pixels[y * 9 + x] > pixels[y * 9 + x + 1])
    return bits


def hamming(a: int, b: int) -> int:
    return (a ^ b).bit_count()


def load_records(path: Path) -> dict[str, dict[str, str]]:
    if not path.exists():
        return {}
    with path.open(encoding="utf-8-sig", newline="") as stream:
        return {row["profile_id"]: row for row in csv.DictReader(stream)}


def write_records(path: Path, rows: dict[str, dict[str, str]]) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    fields = ["profile_id", "profile_name", "file", "status", "source_type", "source_url", "source_license", "model", "model_license", "prompt", "negative_prompt", "seed", "steps", "cfg", "sampler", "scheduler", "width", "height", "bytes", "sha256", "dhash", "generated_at_utc", "note"]
    temporary = path.with_suffix(path.suffix + ".tmp")
    with temporary.open("w", encoding="utf-8", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=fields, extrasaction="ignore")
        writer.writeheader()
        for key in sorted(rows):
            writer.writerow(rows[key])
    temporary.replace(path)


def build_workflow(prompt: str, negative_prompt: str, seed: int) -> dict[str, Any]:
    return {"prompt": {
        "1": {"class_type": "CheckpointLoaderSimple", "inputs": {"ckpt_name": MODEL_NAME}},
        "2": {"class_type": "CLIPTextEncode", "inputs": {"text": prompt, "clip": ["1", 1]}},
        "3": {"class_type": "CLIPTextEncode", "inputs": {"text": negative_prompt, "clip": ["1", 1]}},
        "4": {"class_type": "EmptyLatentImage", "inputs": {"width": 1024, "height": 576, "batch_size": 1}},
        "5": {"class_type": "KSampler", "inputs": {"seed": seed, "steps": 4, "cfg": 1.5, "sampler_name": "euler_ancestral", "scheduler": "normal", "denoise": 1.0, "model": ["1", 0], "positive": ["2", 0], "negative": ["3", 0], "latent_image": ["4", 0]}},
        "6": {"class_type": "VAEDecode", "inputs": {"samples": ["5", 0], "vae": ["1", 2]}},
        "7": {"class_type": "SaveImage", "inputs": {"filename_prefix": "manual_catalog_v2", "images": ["6", 0]}},
    }, "client_id": str(uuid.uuid4())}


SCENE_V1_FINAL_EN = {
    "factory.v1f-aves-posadas-follaje": "a small Andean tanager perched quietly on a mossy branch among layered green cloud-forest leaves, one complete bird clearly visible through an opening in the foliage, soft natural daylight, realistic feather detail, no people or equipment",
    "factory.v1f-colibri-alimentandose": "a single tiny emerald hummingbird hovering naturally while feeding from a bright red tropical flower in a Colombian cloud forest, bird and flower clearly recognizable, natural daylight, no flash, people, or equipment",
    "factory.v1f-ave-pescando": "tight action wildlife photograph centered on a great egret's head at the exact moment it lifts a shiny silver fish sideways in its open beak, the whole fish is plainly visible between the bill, droplets and water splash fall below, clear catch not just a bird standing by water, reed-lined pond softly blurred in the background, natural daylight, no people or equipment",
    "factory.v1f-ave-nocturna-reposo": "a small spectacled owl resting on a branch in a Colombian cloud forest at blue hour, complete bird visible, ambient twilight only, detailed feathers, no flash, people, or equipment",
    "factory.v1f-mamifero-dosel": "a wild three-toed sloth resting high in a Colombian rainforest canopy, face and curved claws visible through leaves, photographed from a distant trail, natural soft daylight, no people or equipment",
    "factory.v1f-mamifero-superficie-acuatica": "a wild river otter briefly surfacing in a calm Colombian wetland channel, head and shoulders with small water ripples visible, natural daylight, respectful distant wildlife photo, no people or equipment",
    "factory.v1f-libelula-en-vuelo": "close wildlife photograph of a large blue dragonfly occupying about one third of the frame, flying freely in mid-air over open water, full insect suspended with a clear air gap underneath and a small reflection directly below on the pond, all four wings spread visibly in flight, sharp identifiable insect and distant uncluttered soft background; no plant, twig, leaf, stem, perch, landing or resting pose, no equipment",
    "factory.v1f-mariposa-contraluz": "a single glasswing butterfly resting on a leaf backlit by gentle morning sun, translucent wings glowing with delicate veins, crisp eye and wing edges, natural tropical garden, no handling or equipment",
    "factory.v1f-rana-bosque-humedo": "a tiny red-eyed tree frog resting naturally on a broad wet green leaf in a Colombian rainforest, complete frog visible with moist skin texture, soft diffused dawn light, no flash, people, or equipment",
    "factory.v1f-orquidea-bosque-nublado": "one delicate native orchid blooming on a mossy branch in a Colombian cloud forest, flower fully visible with fine petal details, cool misty green background and soft diffused light, botanical macro photograph, no people or equipment",
    "factory.v1f-flor-con-viento": "botanical action photograph during a gust: several flower stems bend diagonally in the same wind direction, petals and long grass visibly sweep sideways, a moment of movement is frozen with one flower reasonably crisp while neighboring petals show a small directional motion blur, unmistakably windy meadow rather than still flowers, natural daylight, no hands or equipment",
    "factory.v1f-paramo-frailejones": "a wide Colombian high Andean paramo with distinctive frailejon plants, rolling green slopes and distant misty peaks, natural overcast light, realistic vegetation and scale, no people or equipment",
    "factory.v1f-manglar-reflejos": "a calm Colombian mangrove channel at low tide, intricate mangrove roots reflected in still water beneath a green canopy, soft warm morning light, natural colors, safe boardwalk viewpoint, no people or equipment",
    "factory.v1f-eclipse-solar-filtrado": "documentary astronomy photograph of a partial solar eclipse with an unmistakable black circular Moon silhouette covering roughly two thirds of the bright solar disk, leaving a thick white crescent of the Sun visible on one side; the black edge visibly bites into the sun disk, pale blue daytime sky, photographed only through a certified front-mounted solar filter, no landscape, text or unobscured full Sun",
    "factory.v1f-luciernagas-en-bosque": "realistic long-exposure night photograph of a humid forest filled with at least twenty unmistakably visible bright yellow-green firefly lights, large distinct luminous points and a few short curved light trails scattered through the near foreground and midground, glowing fireflies are the dominant subject and visibly contrast against dark tree trunks and leaves, forest remains secondary and subdued, no flash, people, artificial lamps or equipment",
    "factory.v1f-bioluminiscencia-costera": "night documentary photograph of a tropical beach where a small wave is traced by intensely glowing electric-blue bioluminescent plankton, luminous turquoise blue foam and many tiny blue sparks clearly visible across the wet shoreline, obvious natural glow against nearly black water, moonless sky, safe distant shore, no moon reflection, people, flash or equipment",
}


def prompt_for(row: dict[str, Any], profile: dict[str, Any]) -> str:
    guide = profile.get("manualGuideV2", {})
    subject = SCENE_EN.get(profile["id"]) or SCENE_V1_FINAL_EN.get(profile["id"])
    if not subject:
        subject = next((value for token, value in SCENE_RULES if token in profile["id"]), None)
    if not subject:
        slug = profile["id"].rsplit(".", 1)[-1].replace("-", " ").replace("_", " ")
        subject = f"{row['name']} ({slug}) — {profile.get('description') or profile.get('intent') or guide.get('objective', '')}"
    prefix = "Photorealistic documentary photograph, horizontal 16:9 framing. The intended subject is exactly: "
    astro = any(token in profile["id"] for token in ("moon", "lunar-eclipse", "planets", "planetary-conjunction", "bright-stars", "star-trails", "starry-sky"))
    if astro:
        return prefix + subject + ". Clear recognizable astronomical subject, realistic astrophotography, true-to-life details and scale, natural exposure."
    if profile["id"].startswith("factory.front-"):
        return prefix + subject + ". The finished portrait itself fills the composition; faces and environment only, natural light and believable skin detail."
    if profile["id"] in SCENE_EN:
        return (prefix + subject + ". This subject must be the clear main content and fill the image naturally. "
                "Real photographic lighting, natural colors, natural lens rendering, detailed but not overprocessed. "
                "Horizontal full-bleed photo.")
    objective = guide.get("objective") or profile.get("intent", "")
    return (prefix + f"{subject}. Scene objective: {objective}. "
            "The named subject must be clearly recognizable and dominate the photograph. Real-world lighting, natural color, "
            "realistic optics and fine photographic detail. Full-bleed, unframed documentary photo; show the scene, not camera gear.")


def negative_prompt_for(profile_id: str) -> str:
    base = NEGATIVE_BASE
    if "social-media" in profile_id:
        base = base.replace(", smartphone", "")
    if profile_id.startswith("factory.front-"):
        base += ", camera, camera body, smartphone, phone, selfie stick, photographer, filming equipment, camera rig, tripod, studio lights"
    extra = ""
    if profile_id == "factory.video-night-portrait":
        extra = "camera, camera body, lens, photographer, photography equipment, object held in hands"
    elif profile_id == "factory.street" or "neon-lights" in profile_id or "night-city" in profile_id or profile_id == "factory.rain-urban":
        extra = "street sign, road sign, shop sign, billboard, advertising lettering, readable or gibberish text"
    elif profile_id == "factory.exp-cinematografia-de-neon-standard-video-rear":
        extra = "sign, storefront, billboard, letters, numbers, alphabet, words, symbols, advertisement, writing"
    elif profile_id == "factory.v1f-ave-pescando":
        extra = "empty beak, bird only standing still, fish underwater, no visible catch"
    elif profile_id == "factory.v1f-libelula-en-vuelo":
        extra = "dragonfly perched on branch, insect resting, insect sitting on leaf, branch touching body"
    elif profile_id == "factory.v1f-eclipse-solar-filtrado":
        extra = "total eclipse, annular eclipse, full ring of sunlight, corona, landscape, unfiltered sun"
    elif profile_id == "factory.v1f-luciernagas-en-bosque":
        extra = "empty dark forest, no glowing lights, stars, moon, artificial lamps, light bulbs"
    elif profile_id == "factory.v1f-bioluminiscencia-costera":
        extra = "moonlight reflection, ordinary white wave foam, city lights, boats, artificial blue light"
    elif any(t in profile_id for t in ("moon", "lunar-eclipse", "planets", "planetary-conjunction", "bright-stars")):
        extra = "Earth horizon, landscape, buildings, trees, people, observatory equipment, artistic fantasy planets"
    return f"{base}, {extra}" if extra else base


def queue_one(base: str, prompt: str, negative_prompt: str, seed: int, timeout: int) -> tuple[str, dict[str, Any]]:
    queue = request_json(base.rstrip("/") + "/queue", timeout=10)
    if queue.get("queue_running") or queue.get("queue_pending"):
        raise RuntimeError("ComfyUI already has another running or queued job; leaving its queue untouched.")
    response = request_json(base.rstrip("/") + "/prompt", build_workflow(prompt, negative_prompt, seed), timeout=timeout)
    prompt_id = response["prompt_id"]
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        history = request_json(base.rstrip("/") + "/history/" + urllib.parse.quote(prompt_id), timeout=15)
        item = history.get(prompt_id)
        if item:
            status = item.get("status", {})
            if status.get("status_str") == "error" or status.get("completed") is False and status.get("messages"):
                raise RuntimeError(f"ComfyUI generation failed: {status}")
            outputs = item.get("outputs", {})
            for node in outputs.values():
                images = node.get("images", [])
                if images:
                    return prompt_id, images[0]
        time.sleep(2)
    raise TimeoutError(f"Timed out waiting for ComfyUI prompt {prompt_id}")


def fetch_image(base: str, image_info: dict[str, Any], destination: Path) -> None:
    query = urllib.parse.urlencode({k: image_info[k] for k in ("filename", "subfolder", "type") if k in image_info})
    with urllib.request.urlopen(base.rstrip("/") + "/view?" + query, timeout=60) as response, destination.open("wb") as out:
        while block := response.read(1024 * 1024):
            out.write(block)


def normalize(source: Path, destination: Path) -> None:
    with Image.open(source) as image:
        image = ImageOps.exif_transpose(image).convert("RGB")
        image = ImageOps.fit(image, (960, 540), method=Image.Resampling.LANCZOS, centering=(0.5, 0.5))
        quality = 88
        while True:
            image.save(destination, format="JPEG", quality=quality, optimize=True, progressive=True, subsampling=1)
            size = destination.stat().st_size
            if size <= 100_000 or quality <= 72:
                break
            quality -= 4


def sync_catalog_image_state(catalog: dict[str, Any], records: dict[str, dict[str, str]]) -> None:
    catalog["profileCount"] = len(catalog["profiles"])
    for profile in catalog["profiles"]:
        row = records.get(profile["id"], {})
        done = row.get("status") in {"existing-normalized", "generated-integrated", "commons-integrated"}
        profile.setdefault("image", {})["bundled"] = done
        profile["image"]["illustrative"] = row.get("source_type") == "AI-generated illustrative"
        profile["image"]["path"] = f"app/src/main/res/drawable-nodpi/{profile['image']['expectedResourceName']}.jpg"
    temporary = CATALOG.with_suffix(".json.tmp")
    temporary.write_text(json.dumps(catalog, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    temporary.replace(CATALOG)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--python", type=Path, required=True, help="ComfyUI virtualenv Python executable")
    parser.add_argument("--comfy-dir", type=Path, required=True, help="Installed ComfyUI checkout")
    parser.add_argument("--base-url", default="http://127.0.0.1:8188")
    parser.add_argument("--limit", type=int, default=0, help="Maximum pending images this run; 0 means all")
    parser.add_argument("--profile-id", action="append", default=[], help="Restrict this run to a profile ID; may be repeated")
    parser.add_argument("--replace-profile-id", action="append", default=[], help="Regenerate only a visually rejected AI asset; may be repeated")
    parser.add_argument("--candidate-attempt", type=int, choices=range(4), help="Use one deterministic review seed instead of the normal four-seed retry loop")
    parser.add_argument("--timeout", type=int, default=900)
    parser.add_argument("--existing-only", action="store_true", help="Validate/catalog existing images without generation")
    args = parser.parse_args()

    if not args.python.is_file() or not args.comfy_dir.is_dir():
        raise SystemExit("ComfyUI Python or installation path not found.")
    OUTPUT.mkdir(parents=True, exist_ok=True)
    INPUT.mkdir(parents=True, exist_ok=True)
    RESULTS.mkdir(parents=True, exist_ok=True)
    catalog = json.loads(CATALOG.read_text(encoding="utf-8"))
    profiles = {p["id"]: p for p in catalog["profiles"]}
    with SOURCE_CSV.open(encoding="utf-8-sig", newline="") as stream:
        manifest_rows = list(csv.DictReader(stream))
    manifest_ids = [row["id"] for row in manifest_rows]
    if len(set(profiles)) != len(profiles) or len(set(manifest_ids)) != len(manifest_ids) or set(profiles) != set(manifest_ids):
        raise SystemExit("Catalog and image-production inventory must contain the same unique profile IDs.")

    records = load_records(MANIFEST)
    replace_ids = set(args.replace_profile_id)
    unknown_replace_ids = replace_ids - set(profiles)
    if unknown_replace_ids:
        raise SystemExit("Unknown replacement profile ID(s): " + ", ".join(sorted(unknown_replace_ids)))
    invalid_replace_ids = {
        profile_id for profile_id in replace_ids
        if records.get(profile_id, {}).get("status") != "generated-integrated"
    }
    if invalid_replace_ids:
        raise SystemExit("Only currently integrated AI illustrations may be replaced: " + ", ".join(sorted(invalid_replace_ids)))
    used_hashes: set[str] = set()
    used_dhashes: set[int] = set()
    source_manifest = {}
    source_manifest_path = ROOT / "docs/V1-photo-manifest.csv"
    if source_manifest_path.exists():
        with source_manifest_path.open(encoding="utf-8-sig", newline="") as stream:
            source_manifest = {r["ProfileId"]: r for r in csv.DictReader(stream)}
    originals = RESULTS / "originals"
    originals.mkdir(parents=True, exist_ok=True)
    for row in manifest_rows:
        old = records.get(row["id"], {})
        if row["status"] == "existing_in_repo":
            output = OUTPUT / row["file"]
            source = output if output.exists() else output.with_suffix(".png")
            if not source.exists():
                raise SystemExit(f"Existing catalog image is missing: {row['id']} ({row['file']})")
            backup = originals / source.name
            if not backup.exists():
                import shutil
                shutil.copy2(source, backup)
            source_sha = file_sha(backup)
            normalized = INPUT / f"{safe_name(row['id'])}.normalized.jpg"
            normalize(backup, normalized)
            if source.resolve() == output.resolve():
                normalized.replace(output)
            else:
                normalized.replace(output)
                if file_sha(source) != source_sha or not backup.exists() or file_sha(backup) != source_sha:
                    raise RuntimeError(f"Could not verify backup before retiring old extension: {row['id']}")
                source.unlink()
            sha = file_sha(output)
            phash = dhash(output)
            source_row = source_manifest.get(row["id"], {})
            records[row["id"]] = {**old, "profile_id": row["id"], "profile_name": row["name"], "file": row["file"], "status": "existing-normalized", "source_type": "verified-existing-source", "source_url": source_row.get("SourcePage", ""), "source_license": source_row.get("License", ""), "model": "", "model_license": "", "bytes": str(output.stat().st_size), "width": "960", "height": "540", "sha256": sha, "dhash": f"{phash:016x}", "note": f"Normalized to 960x540 JPEG; original source SHA-256 {source_sha}; source/licence details in docs/V1-photo-manifest.csv."}
            used_hashes.add(sha); used_dhashes.add(phash)
        else:
            records.setdefault(row["id"], {"profile_id": row["id"], "profile_name": row["name"], "file": row["file"], "status": "pending-generation", "source_type": "", "note": row.get("brief", "")})
    for profile_id, record in records.items():
        if profile_id in replace_ids:
            continue
        if record.get("status") not in {"existing-normalized", "generated-integrated", "commons-integrated"}:
            continue
        image_path = OUTPUT / record.get("file", "")
        if not image_path.is_file():
            continue
        sha = record.get("sha256") or file_sha(image_path)
        phash_text = record.get("dhash", "")
        phash = int(phash_text, 16) if phash_text else dhash(image_path)
        used_hashes.add(sha)
        used_dhashes.add(phash)
    write_records(MANIFEST, records)
    if args.existing_only:
        sync_catalog_image_state(catalog, records)
        print(f"Image records: {len(records)}; normalized source images: {sum(r['status'] == 'existing-normalized' for r in records.values())}; pending: {sum(r['status'] == 'pending-generation' for r in records.values())}")
        return 0

    process = None
    log_file = None
    own_server = False
    if not wait_server(args.base_url, seconds=2):
        log_path = RESULTS / "comfyui-server.log"
        log_file = log_path.open("ab")
        process = subprocess.Popen([str(args.python), str(args.comfy_dir / "main.py"), "--listen", "127.0.0.1", "--port", urllib.parse.urlparse(args.base_url).port.__str__(), "--disable-auto-launch", "--output-directory", str(INPUT)], cwd=args.comfy_dir, stdout=log_file, stderr=subprocess.STDOUT, creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
        own_server = True
        if not wait_server(args.base_url, seconds=240):
            process.terminate()
            raise SystemExit(f"Local ComfyUI did not start; see {log_path}")

    try:
        selected_ids = set(args.profile_id)
        pending = [
            r for r in manifest_rows
            if (records.get(r["id"], {}).get("status") == "pending-generation" or r["id"] in replace_ids)
            and (not selected_ids or r["id"] in selected_ids)
        ]
        if args.limit > 0:
            pending = pending[:args.limit]
        total = len(pending)
        for index, row in enumerate(pending, 1):
            if (OUTPUT / row["file"]).exists() and row["id"] not in replace_ids:
                raise RuntimeError(f"Unmanifested existing image would be overwritten: {row['id']} ({row['file']})")
            profile = profiles[row["id"]]
            prompt = prompt_for(row, profile)
            chosen = None
            attempts = [args.candidate_attempt] if args.candidate_attempt is not None else range(4)
            for attempt in attempts:
                seed = int(hashlib.sha256(f"{row['id']}:{attempt}".encode()).hexdigest()[:15], 16)
                prompt_id, image_info = queue_one(args.base_url, prompt, negative_prompt_for(row["id"]), seed, args.timeout)
                generated = INPUT / f"{safe_name(row['id'])}_{prompt_id}.png"
                fetch_image(args.base_url, image_info, generated)
                normalized = INPUT / f"{safe_name(row['id'])}.jpg"
                normalize(generated, normalized)
                sha = file_sha(normalized)
                phash = dhash(normalized)
                if sha in used_hashes or any(hamming(phash, other) <= 3 for other in used_dhashes):
                    generated.unlink(missing_ok=True); normalized.unlink(missing_ok=True)
                    print(f"RETRY similar image {row['id']} attempt {attempt + 1}", flush=True)
                    continue
                chosen = (generated, normalized, sha, phash, seed, prompt)
                break
            if chosen is None:
                if row["id"] not in replace_ids:
                    records[row["id"]] = {"profile_id": row["id"], "profile_name": row["name"], "file": row["file"], "status": "needs-review-duplicate", "source_type": "AI illustrative", "model": MODEL_NAME, "model_license": MODEL_LICENSE, "source_url": MODEL_URL, "note": "Four seeds were perceptually too close to an existing asset; not integrated."}
                    write_records(MANIFEST, records)
                print(f"PENDING REVIEW {index}/{total}: {row['id']}; previous verified asset preserved", flush=True)
                continue
            generated, normalized, sha, phash, seed, saved_prompt = chosen
            destination = OUTPUT / row["file"]
            if destination.exists():
                if row["id"] not in replace_ids:
                    raise RuntimeError(f"Unmanifested existing image would be overwritten: {row['id']} ({row['file']})")
                rejected = RESULTS / "review-replacements"
                rejected.mkdir(parents=True, exist_ok=True)
                backup = rejected / f"{safe_name(row['id'])}.before-review.jpg"
                import shutil
                shutil.copy2(destination, backup)
                if file_sha(backup) != file_sha(destination):
                    raise RuntimeError(f"Could not preserve the previous asset before replacement: {row['id']}")
            normalized.replace(destination)
            used_hashes.add(sha); used_dhashes.add(phash)
            records[row["id"]] = {"profile_id": row["id"], "profile_name": row["name"], "file": row["file"], "status": "generated-integrated", "source_type": "AI-generated illustrative", "source_url": MODEL_URL, "source_license": "No separate license claimed for output; consult model agreement and applicable law", "model": MODEL_NAME, "model_license": MODEL_LICENSE, "prompt": saved_prompt, "negative_prompt": negative_prompt_for(row["id"]), "seed": str(seed), "steps": "4", "cfg": "1.5", "sampler": "euler_ancestral", "scheduler": "normal", "width": "960", "height": "540", "bytes": str(destination.stat().st_size), "sha256": sha, "dhash": f"{phash:016x}", "generated_at_utc": datetime.now(timezone.utc).isoformat(), "note": "Illustrative local generation; no separate output license is claimed. Stability AI states outputs are owned to the extent permitted by law and makes distributor responsible for determining redistribution appropriateness. Not evidence that recommended settings captured the image."}
            write_records(MANIFEST, records)
            print(f"GENERATED {index}/{total}: {row['id']} ({destination.stat().st_size} bytes)", flush=True)
            generated.unlink(missing_ok=True)
        sync_catalog_image_state(catalog, records)
        if not own_server:
            queue = request_json(args.base_url.rstrip("/") + "/queue", timeout=10)
            if not queue.get("queue_running") and not queue.get("queue_pending"):
                post_json(args.base_url.rstrip("/") + "/free", {"unload_models": True, "free_memory": True}, timeout=30)
    finally:
        if own_server and process and process.poll() is None:
            process.terminate()
            try:
                process.wait(timeout=20)
            except subprocess.TimeoutExpired:
                process.kill()
        if log_file:
            log_file.close()
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (OSError, RuntimeError, TimeoutError, urllib.error.URLError, KeyError, ValueError) as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        raise SystemExit(2)
