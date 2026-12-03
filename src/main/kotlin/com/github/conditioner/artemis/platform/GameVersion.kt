package com.github.conditioner.artemis.platform

import com.github.conditioner.artemis.platform.minecraft189.Minecraft189Platform

/** Supported game versions and their concrete platform adapters. */
enum class GameVersion(val versionString: String, private val adapter: GamePlatform?) {
    ONE_EIGHT_NINE("1.8.9", Minecraft189Platform()),
    UNKNOWN("", null);

    val platform: GamePlatform
        get() = adapter ?: throw IllegalStateException("Unsupported Minecraft version")

    companion object {
        /** Returns UNKNOWN for unsupported or null version names. */
        @JvmStatic
        fun parse(versionName: String?): GameVersion =
            entries.firstOrNull { it.versionString == versionName } ?: UNKNOWN
    }
}
