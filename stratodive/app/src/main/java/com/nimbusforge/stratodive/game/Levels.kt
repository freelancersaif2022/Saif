package com.nimbusforge.stratodive.game

import androidx.compose.ui.graphics.Color

enum class Terrain { BEACH, MEADOW, DESERT, FOREST, LAKE, SNOW, CITY, TUNDRA, CANYON, ISLAND }

enum class ObType { METEOR, SATELLITE, BALLOON, JET, STORM, BIRDS, HOT_AIR, DRONE }

data class Level(
    val number: Int,
    val name: String,
    val place: String,
    val startAlt: Int,          // meters
    val freefallSeconds: Float,
    val obstacleEvery: Float,   // seconds between obstacle spawns
    val wind: Float,            // fraction of screen width per second
    val terrain: Terrain,
    val skyTint: Color,         // low altitude horizon tint
    val night: Boolean = false,
    val aurora: Boolean = false,
    val targetRadius: Float = 0.10f // fraction of width
)

object Levels {
    const val DEPLOY_ALT = 1500

    val all = listOf(
        Level(1, "Coastal Hop", "Tropical beach", 4000, 30f, 1.45f, 0.02f, Terrain.BEACH, Color(0xFF9BE3FF)),
        Level(2, "Meadow Drop", "Green countryside", 6000, 34f, 1.30f, 0.03f, Terrain.MEADOW, Color(0xFFB8E8FF)),
        Level(3, "Desert Mirage", "Golden dunes", 8000, 38f, 1.18f, 0.04f, Terrain.DESERT, Color(0xFFFFD7A0)),
        Level(4, "Thunder Valley", "Stormy forest", 10000, 42f, 1.05f, 0.05f, Terrain.FOREST, Color(0xFFA9B8CF)),
        Level(5, "Jetstream", "Mountain lake", 12000, 46f, 0.95f, 0.07f, Terrain.LAKE, Color(0xFFA8DBFF)),
        Level(6, "Frozen Peaks", "Snowy summit", 15000, 50f, 0.88f, 0.06f, Terrain.SNOW, Color(0xFFD8ECFF), targetRadius = 0.09f),
        Level(7, "City Lights", "Rooftop helipad", 18000, 54f, 0.80f, 0.06f, Terrain.CITY, Color(0xFFFFB38A), night = true, targetRadius = 0.085f),
        Level(8, "Aurora Run", "Polar tundra", 22000, 58f, 0.74f, 0.07f, Terrain.TUNDRA, Color(0xFF3C5C8C), night = true, aurora = true, targetRadius = 0.085f),
        Level(9, "Stratosphere", "Red canyon", 30000, 62f, 0.68f, 0.08f, Terrain.CANYON, Color(0xFFFFC499), targetRadius = 0.08f),
        Level(10, "Edge of Space", "Paradise island", 39000, 66f, 0.62f, 0.09f, Terrain.ISLAND, Color(0xFFFFD2A6), targetRadius = 0.075f),
    )

    /** Obstacles that realistically appear at a given altitude (meters). */
    fun obstaclesAt(alt: Float, level: Level): List<ObType> {
        val list = ArrayList<ObType>(4)
        if (alt > 26000) { list += ObType.METEOR; list += ObType.SATELLITE }
        if (alt in 14000f..36000f) list += ObType.BALLOON
        if (alt in 8000f..14500f) list += ObType.JET
        if (alt in 3000f..11000f && level.number >= 3) list += ObType.STORM
        if (alt < 5500) list += ObType.BIRDS
        if (alt < 3500 && level.number >= 2) list += ObType.HOT_AIR
        if (alt < 2800 && level.number >= 4) list += ObType.DRONE
        if (list.isEmpty()) list += ObType.BIRDS
        return list
    }
}
