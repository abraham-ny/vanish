package com.vitalsoft.vanish

/** Links and constants shown in About / Donate. Same values as qml/js/config.js. */
object AppInfo {
    const val APP_NAME = "Vanish"
    const val DEV_NAME = "Abraham (Vitalsoft)"
    const val DEV_WEBSITE = "https://abrahamonline.netlify.app"
    const val DEV_GITHUB = "https://github.com/abraham-ny"
    // TODO: point these at the real repo / feedback page / donation links.
    const val SOURCE_URL = "https://github.com/abraham-ny/vanish"
    const val FEEDBACK_URL = "https://abrahamonline.netlify.app"
    val DONATE_LINKS = listOf(
        "Support project" to "https://ko-fi.com/abrahamny",
        "Visit developer website" to "https://abrahamonline.netlify.app"
    )

    /** Master feedback chat (created by backend setup()). */
    const val FEEDBACK_CODE = "FEEDBACK"
}
