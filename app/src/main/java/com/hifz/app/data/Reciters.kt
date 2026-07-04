package com.hifz.app.data

import androidx.compose.ui.graphics.Color

/**
 * Reciters available for playback and (mock) scoring reference.
 * Audio is served per-ayah from cdn.islamic.network; bitrate varies by edition.
 */
data class Reciter(
    val id: String,
    val name: String,
    val shortName: String,
    val cdnEdition: String,
    val bitrate: Int,
    val avatarColor: Color,
    val initials: String,
) {
    fun audioUrl(globalAyah: Int): String =
        "https://cdn.islamic.network/quran/audio/$bitrate/$cdnEdition/$globalAyah.mp3"
}

object Reciters {
    val all = listOf(
        Reciter(
            id = "alafasy",
            name = "Mishary Alafasy",
            shortName = "Alafasy",
            cdnEdition = "ar.alafasy",
            bitrate = 128,
            avatarColor = Color(0xFF2E6B54),
            initials = "MA",
        ),
        Reciter(
            id = "abdulbasit",
            name = "Abdul Basit (Murattal)",
            shortName = "Abdul Basit",
            cdnEdition = "ar.abdulbasitmurattal",
            bitrate = 64,
            avatarColor = Color(0xFF8A6D3B),
            initials = "AB",
        ),
        Reciter(
            id = "abdulsamad",
            name = "Abdul Basit (Mujawwad)",
            shortName = "A. Basit · Mujawwad",
            cdnEdition = "ar.abdulsamad",
            bitrate = 64,
            avatarColor = Color(0xFFB07A2E),
            initials = "AM",
        ),
        Reciter(
            id = "husary",
            name = "Mahmoud Al-Husary",
            shortName = "Al-Husary",
            cdnEdition = "ar.husary",
            bitrate = 128,
            avatarColor = Color(0xFF41608A),
            initials = "MH",
        ),
        Reciter(
            id = "minshawi",
            name = "Mohamed Al-Minshawi",
            shortName = "Al-Minshawi",
            cdnEdition = "ar.minshawi",
            bitrate = 128,
            avatarColor = Color(0xFF6B8E4E),
            initials = "MN",
        ),
        Reciter(
            id = "minshawimujawwad",
            name = "Al-Minshawi (Mujawwad)",
            shortName = "Minshawi · Mujawwad",
            cdnEdition = "ar.minshawimujawwad",
            bitrate = 64,
            avatarColor = Color(0xFF4E7D6B),
            initials = "MJ",
        ),
        Reciter(
            id = "shaatree",
            name = "Abu Bakr Ash-Shaatree",
            shortName = "Ash-Shaatree",
            cdnEdition = "ar.shaatree",
            bitrate = 128,
            avatarColor = Color(0xFF7A4A63),
            initials = "BS",
        ),
        Reciter(
            id = "hanirifai",
            name = "Hani Ar-Rifai",
            shortName = "Hani Rifai",
            cdnEdition = "ar.hanirifai",
            bitrate = 64,
            avatarColor = Color(0xFF9C5A3C),
            initials = "HR",
        ),
        Reciter(
            id = "shuraim",
            name = "Saud Al-Shuraim",
            shortName = "Al-Shuraim",
            cdnEdition = "ar.saoodshuraym",
            bitrate = 64,
            avatarColor = Color(0xFF3B6B7A),
            initials = "SS",
        ),
        Reciter(
            id = "sudais",
            name = "Abdurrahman As-Sudais",
            shortName = "As-Sudais",
            cdnEdition = "ar.abdurrahmaansudais",
            bitrate = 64,
            avatarColor = Color(0xFF5E4E8A),
            initials = "SD",
        ),
        Reciter(
            id = "muaiqly",
            name = "Maher Al Muaiqly",
            shortName = "Al Muaiqly",
            cdnEdition = "ar.mahermuaiqly",
            bitrate = 128,
            avatarColor = Color(0xFF8A5A5A),
            initials = "MM",
        ),
    )

    fun byId(id: String): Reciter = all.firstOrNull { it.id == id } ?: all.first()
}
