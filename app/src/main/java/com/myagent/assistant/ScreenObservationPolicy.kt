package com.myagent.assistant

/** Input limits for explicit Android screen observations and accessibility summaries. */
internal object ScreenObservationPolicy {
    const val MAX_TEXT_CHARS = 20_000
    const val MAX_SNAPSHOT_ITEMS = 500
    const val MAX_VISIBLE_CONTROLS = 200
    const val MAX_TARGET_LABEL_CHARS = 240

    fun textLimit(requested: Int): Int =
        requested.coerceIn(0, MAX_TEXT_CHARS)

    fun snapshotLimit(requested: Int): Int =
        requested.coerceIn(0, MAX_SNAPSHOT_ITEMS)

    fun controlLimit(requested: Int): Int =
        requested.coerceIn(0, MAX_VISIBLE_CONTROLS)

    fun acceptsTargetLength(chars: Int): Boolean =
        chars in 1..MAX_TARGET_LABEL_CHARS
}
