package com.example.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose routes for KlawdE.
 */
sealed interface KlawdERoute {
    @Serializable
    data object Today : KlawdERoute

    @Serializable
    data object Homework : KlawdERoute

    @Serializable
    data object Grades : KlawdERoute

    @Serializable
    data object Profile : KlawdERoute
}
