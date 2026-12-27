package com.jonyprog.slock.domain

enum class UnlockMode(
    val title: String,
    val badge: String,
    val shortDescription: String,
    val gestureHint: String
) {
    CHRONO_ECLIPSE(
        title = "Eclipse-Drehrad",
        badge = "Empfohlen",
        shortDescription = "Doppeltipp auf die Stunden weckt den Lichtring um die Minuten — dann 180° drehen.",
        gestureHint = "2× auf Stunden tippen, dann 180° um Minuten ziehen"
    ),
    RHYTHM_KNOCK(
        title = "Takt-Schlüssel",
        badge = "Unsichtbar",
        shortDescription = "Geheimer 2–1 Klopfrhythmus: Tap-Tap, kurze Pause, Tap. Ohne sichtbare Steuerung.",
        gestureHint = "Tap-Tap · kurze Pause · Tap"
    ),
    HOUR_TO_MINUTE_HOLD(
        title = "Stunden-Brücke",
        badge = "Einhand",
        shortDescription = "Stunden kurz halten, dann ohne Absetzen auf die Minuten gleiten und loslassen nach Impuls.",
        gestureHint = "Stunden halten → zu Minuten gleiten → halten"
    )
}
