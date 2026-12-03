package com.drivesense.ai.navigation

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val DASHBOARD = "dashboard"
    const val MONITORING = "monitoring"
    const val SETTINGS = "settings"
    const val HISTORY = "history"
    const val TRIP_ARG = "tripId"
    const val TRIP_SUMMARY = "trip/{tripId}"

    fun tripSummary(id: Long) = "trip/$id"
}
