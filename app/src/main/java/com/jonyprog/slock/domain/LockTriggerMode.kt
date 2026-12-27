package com.jonyprog.slock.domain

enum class LockTriggerMode(
    val title: String,
    val badge: String,
    val shortDescription: String
) {
    MENU_TAP(
        title = "Menü-Auswahl",
        badge = "Standard",
        shortDescription = "Tipp auf das Symbol öffnet das Menü (Sperren, Einstellungen, Schließen)."
    ),
    SINGLE_TAP_LOCK(
        title = "1-Tap Direkt-Sperre",
        badge = "Schnell",
        shortDescription = "Kurzer Tipp sperrt sofort. Langes Halten öffnet Einstellungen & Schließen."
    ),
    DOUBLE_TAP_LOCK(
        title = "Doppeltipp-Sperre",
        badge = "Sicher",
        shortDescription = "Doppeltipp sperrt sofort. Einzeltipp öffnet das Menü."
    )
}
