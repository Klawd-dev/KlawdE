package com.example.data.remote

/**
 * Real school.mos.ru API configuration.
 * Supports both familyweb and familymp subsystems with automatic fallback.
 */
object MeshApiConfig {
    const val BASE_URL: String = "https://school.mos.ru"
    const val LOGIN_URL: String = "https://login.mos.ru"

    // Profile
    const val PATH_PROFILE: String = "/api/family/web/v1/profile"
    const val PATH_PROFILE_MOBILE: String = "/api/family/mobile/v1/profile"

    // Schedule
    const val PATH_SCHEDULE: String = "/api/family/web/v1/schedule"
    const val PATH_SCHEDULE_MOBILE: String = "/api/family/mobile/v1/schedule"
    const val PATH_SCHEDULE_SHORT: String = "/api/family/web/v1/schedule/short"

    // Homeworks & Grades
    const val PATH_HOMEWORKS: String = "/api/family/web/v1/homeworks"
    const val PATH_HOMEWORKS_MOBILE: String = "/api/family/mobile/v1/homeworks"

    const val PATH_GRADES: String = "/api/family/web/v1/marks"
    const val PATH_GRADES_MOBILE: String = "/api/family/mobile/v1/marks"

    // Attendance / Visits
    const val PATH_VISITS: String = "/api/family/web/v1/visits"
    const val PATH_VISITS_MOBILE: String = "/api/family/mobile/v1/visits"

    // Moskvenok billing & balance
    const val PATH_DAYS_BALANCE_INFO: String = "/api/family/web/v1/days_balance_info"
    const val PATH_DAYS_BALANCE_INFO_MOBILE: String = "/api/family/mobile/v1/days_balance_info"
    const val PATH_BILLING_BALANCE: String = "/api/family/web/v1/billing/balance"
    const val PATH_BILLING_BALANCE_MOBILE: String = "/api/family/mobile/v1/billing/balance"
    const val PATH_BILLING_OPERATIONS: String = "/api/family/web/v1/billing/operations"
    const val PATH_BILLING_OPERATIONS_MOBILE: String = "/api/family/mobile/v1/billing/operations"
    const val PATH_BILLING_TRANSACTIONS: String = "/api/family/web/v1/billing/transactions"

    // Canteen meals & menu
    const val PATH_MEALS_MOBILE: String = "/api/family/mobile/v1/meals"
    const val PATH_MEALS_WEB: String = "/api/family/web/v1/meals"
    const val PATH_MENU_WEB: String = "/api/family/web/v1/menu"
    const val PATH_MENU_MOBILE: String = "/api/family/mobile/v1/menu"
    const val PATH_MEAL_ORDERS: String = "/api/family/web/v1/day_balance_info"

    // Notifications & events
    const val PATH_NOTIFICATIONS_WEB: String = "/api/family/web/v1/notifications/search"
    const val PATH_NOTIFICATIONS_MOBILE: String = "/api/family/mobile/v1/notifications"
    const val PATH_EVENT_CALENDAR: String = "/api/eventcalendar/v1/api/events"

    // Headers
    const val HEADER_AUTH_TOKEN: String = "Auth-Token"
    const val HEADER_AUTHORIZATION: String = "Authorization"
    const val HEADER_MES_SUBSYSTEM: String = "x-mes-subsystem"
    const val HEADER_PROFILE_ID: String = "Profile-Id"
    const val HEADER_ACCEPT: String = "Accept"
    const val HEADER_COOKIE: String = "Cookie"

    const val SUBSYSTEM_WEB: String = "familyweb"
    const val SUBSYSTEM_MOBILE: String = "familymp"

    const val CONNECT_TIMEOUT_SEC: Long = 12L
    const val READ_TIMEOUT_SEC: Long = 20L
    const val WRITE_TIMEOUT_SEC: Long = 12L
    const val MAX_RETRY_ATTEMPTS: Int = 2
    const val INITIAL_BACKOFF_MS: Long = 450L

    val isRemoteConfigured: Boolean = true
}
