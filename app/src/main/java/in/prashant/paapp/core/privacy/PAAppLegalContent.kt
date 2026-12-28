package `in`.prashant.paapp.core.privacy

/**
 * Offline-accessible privacy policy, terms of use, and permission breakdown strings
 * matching PRIVACY_POLICY.md, TERMS_OF_USE.md, and context/PRIVACY_AUDIT.md verbatim.
 */
object PAAppLegalContent {

    const val EXTERNAL_POLICY_URL_PLACEHOLDER: String = "" // TODO: Set verified public HTTPS URL prior to distribution
    const val SUPPORT_EMAIL_PLACEHOLDER: String = "[TODO: Insert verified developer email prior to distribution]"

    val privacyPolicySections: List<Pair<String, String>> = listOf(
        "Local-first by default" to
            "PA-App does not require an account, login, cloud sync, ad SDK, or crash/analytics tracker. Your profile, tasks, reminders, alarms, activity sessions, and recorded GPS routes stay strictly inside private device storage.",
        "Home street map & tile requests" to
            "When you grant Location permission for the Home live map, MapLibre Native fetches vector map tiles (z/x/y coordinates) over HTTPS from OpenFreeMap / OpenStreetMap (https://tiles.openfreemap.org/planet). Those HTTP requests inherently carry standard network metadata (device IP and visible map area) to the tile host, without attaching your name or tasks. Revoking Location or turning off Location stops map tile fetching around your position.",
        "Location & Activity tracking" to
            "PA-App never requests background location permission. Home reads location only while visible on screen. Activity sessions record GPS coordinates only after you press Start with Route GPS enabled, using a visible foreground service notification until Pause or Finish.",
        "Google Play Services" to
            "Location fixes use Android's Fused Location Provider (com.google.android.gms:play-services-location), which is subject to your device's Google Location Accuracy settings.",
        "Device backups, retention & deletion" to
            "Private PA-App databases, DataStore preferences, and local photos are excluded from Android cloud backups and device transfers so GPS trails and tasks stay under your control. You can export portable JSON backups, apply confirmed retention cleanup, or delete all local app data anytime here. Standard HTTP tile logs or cached tiles already handled by external map providers are governed by their policies.",
        "Developer contact & status" to
            "Draft policy status: Not yet publication-ready until owner contact details ($SUPPORT_EMAIL_PLACEHOLDER) and a permanent public HTTPS URL are added.",
    )

    val termsOfUseSections: List<Pair<String, String>> = listOf(
        "Personal productivity companion" to
            "PA-App provides local scheduling, reminders, focus alarms, and activity session tracking without accounts or remote servers.",
        "Platform reliability" to
            "Android battery optimization, Doze restrictions, and permission settings affect exact alarms, full-screen alerts, and GPS availability. Never rely solely on PA-App for safety-critical or medical alerts.",
        "Non-medical fitness estimates" to
            "Steps depend on hardware sensor availability; GPS distance depends on device signal precision; calorie counts are conservative estimates requiring session duration and optional body weight. Nothing in PA-App is medical or diagnostic advice.",
        "Third-party attribution" to
            "Map streets are rendered using MapLibre Native (BSD-2) and © OpenMapTiles · © OpenStreetMap contributors data under the Open Database License (ODbL).",
        "Developer contact & status" to
            "Draft Terms status: Subject to owner legal review ($SUPPORT_EMAIL_PLACEHOLDER).",
    )
}
