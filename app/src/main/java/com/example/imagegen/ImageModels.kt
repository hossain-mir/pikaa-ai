package com.example.imagegen

data class GeneratedImageItem(
    val id: String = System.currentTimeMillis().toString(),
    val prompt: String,
    val style: String,
    val imageUrl: String? = null,
    val localUri: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val seed: Long = (100000L..999999999L).random()
)

object ImageStylePresets {
    data class StylePreset(
        val id: String,
        val label: String,
        val promptSuffix: String,
        val iconEmoji: String
    )

    val PRESETS = listOf(
        StylePreset("photorealistic", "Photorealistic", "ultra realistic, 8k resolution, cinematic lighting, photorealistic photography, sharp focus, masterwork", "📸"),
        StylePreset("anime", "Anime & Manga", "modern Makoto Shinkai studio anime style, vibrant aesthetic, highly detailed anime art, beautiful lighting", "✨"),
        StylePreset("cyberpunk", "Cyberpunk Neon", "cyberpunk neon aesthetic, glowing neon lights, futuristic city lights, dark moody high tech ambiance", "🌃"),
        StylePreset("digital_art", "Digital Painting", "award-winning digital concept art, trending on ArtStation, dynamic brush strokes, lush atmosphere", "🎨"),
        StylePreset("3d_render", "3D Pixar Render", "cute 3D character render, octane render, smooth volumetric lighting, Pixar Disney 3D style", "🧸"),
        StylePreset("fantasy", "Epic Fantasy", "epic mythical fantasy concept art, magical glowing runes, ethereal fantasy kingdom, majestic landscape", "🐉"),
        StylePreset("watercolor", "Watercolor", "soft impressionistic watercolor painting, paper texture, delicate colorful watercolor wash", "🖌️"),
        StylePreset("retro_synth", "Retro Vaporwave", "80s retro synthwave, neon grid horizon, vintage aesthetic, magenta cyan chrome", "📼")
    )
}
