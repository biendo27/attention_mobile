package dev.attention

internal const val YOUTUBE = "com.google.android.youtube"
internal const val INSTAGRAM = "com.instagram.android"
internal const val FACEBOOK = "com.facebook.katana"
internal val supported = setOf(YOUTUBE, INSTAGRAM, FACEBOOK)

internal fun AttentionState.protectedIds(): Set<String> = if (!protection) emptySet() else
    (apps[Group.PROMPT].orEmpty() + apps[Group.BLOCK].orEmpty()) - apps[Group.ALLOW].orEmpty()

// Never infer a feed from a mention, caption, or an unselected navigation tab.
internal fun feed(app: String, visible: Set<String>, selected: Set<String>): Boolean {
    val protected = listOf("search", "direct", "inbox", "chat", "message", "comment", "composer")
    if (visible.any { id -> protected.any { it in id } }) return false
    return when (app) {
        YOUTUBE -> "reel_watch_fragment" in visible &&
            ("reel_player_page_container" in visible || "reel_recycler" in visible)
        INSTAGRAM -> ("clips_viewer_view_pager" in visible && "clips_viewer_root" in visible) ||
            ("feed_tab" in selected && "feed_recycler_view" in visible)
        FACEBOOK -> ("reels_viewer" in visible && "reels_player" in visible) ||
            ("news_feed_tab" in selected && "news_feed_recycler_view" in visible)
        else -> false
    }
}
