package com.example.pw1_tv_32_tymoshchenko.ui.navigation

/**
 * Маршрути навігації застосунку управління мікрогрідом (Варіант 19).
 */
sealed class Screen(val route: String) {
    sealed class AdvancedScreen(val title: String) : Screen(title) {
        object MainScreen : AdvancedScreen("microgrid_main_menu")
        object SolarForecast : AdvancedScreen("microgrid_solar_forecast")
        object History : AdvancedScreen("microgrid_history")
        object RepositoryBoard : AdvancedScreen("microgrid_repository_board")
        object ErrorTest : AdvancedScreen("microgrid_error_test")
        object StreamTelemetry : AdvancedScreen("microgrid_stream_telemetry")
        object SitesCatalog : AdvancedScreen("microgrid_sites_catalog")
        object SitesFilter : AdvancedScreen("microgrid_sites_filter")
        object SitesMapGps : AdvancedScreen("microgrid_sites_map_gps")
        object SensorMonitor : AdvancedScreen("microgrid_sensor_monitor")
        object NotificationCenter : AdvancedScreen("microgrid_notifications")
        object PowerChart : AdvancedScreen("microgrid_power_chart")
        object TurbineGauge : AdvancedScreen("microgrid_turbine_gauge")
    }
}