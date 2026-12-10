package com.example.bloqueadopamina

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

/**
 * Detecta las pantallas "adictivas" mirando los IDs de las vistas de Instagram y YouTube
 * y te saca de ellas. IMPORTANTE: Instagram y YouTube cambian estos IDs con las
 * actualizaciones; si algo deja de bloquearse, hay que actualizar las listas de abajo.
 */
class BlockerService : AccessibilityService() {

    private var lastAction = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (pkg != IG && pkg != YT) return

        val now = System.currentTimeMillis()
        if (now - lastAction < 700) return

        val root = rootInActiveWindow ?: return
        try {
            when (pkg) {
                IG -> handleInstagram(root)
                YT -> handleYoutube(root)
            }
        } finally {
            root.recycle()
        }
    }

    // ---------- Instagram ----------

    private fun handleInstagram(root: AccessibilityNodeInfo) {
        // 1) Reels (pestaña Reels o visor de Reels a pantalla completa)
        if (Prefs.get(this, Prefs.IG_REELS)) {
            val inReelsTab = isSelected(root, IG, "clips_tab")
            val inReelsViewer = IG_REELS_IDS.any { has(root, IG, it) }
            if (inReelsTab || inReelsViewer) {
                if (inReelsTab && leaveInstagramTo(root)) return
                block(back = true)
                return
            }
        }
        // 2) Inicio con publicaciones
        if (Prefs.get(this, Prefs.IG_FEED) && isSelected(root, IG, "feed_tab")) {
            if (!leaveInstagramTo(root)) block(back = false)
        }
    }

    /** Intenta llevarte a mensajes o perfil. Devuelve true si lo consiguió. */
    private fun leaveInstagramTo(root: AccessibilityNodeInfo): Boolean {
        for (tab in listOf("direct_tab", "profile_tab")) {
            val node = root.findAccessibilityNodeInfosByViewId("$IG:id/$tab").firstOrNull()
            if (node != null && clickNode(node)) {
                lastAction = System.currentTimeMillis()
                toast()
                return true
            }
        }
        return false
    }

    // ---------- YouTube ----------

    private fun handleYoutube(root: AccessibilityNodeInfo) {
        if (!Prefs.get(this, Prefs.YT_SHORTS)) return
        if (YT_SHORTS_IDS.any { has(root, YT, it) }) block(back = true)
    }

    // ---------- Utilidades ----------

    private fun has(root: AccessibilityNodeInfo, pkg: String, id: String): Boolean =
        root.findAccessibilityNodeInfosByViewId("$pkg:id/$id").isNotEmpty()

    private fun isSelected(root: AccessibilityNodeInfo, pkg: String, id: String): Boolean =
        root.findAccessibilityNodeInfosByViewId("$pkg:id/$id").any { it.isSelected }

    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        var n: AccessibilityNodeInfo? = node
        while (n != null && !n.isClickable) n = n.parent
        return n?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
    }

    private fun block(back: Boolean) {
        lastAction = System.currentTimeMillis()
        performGlobalAction(if (back) GLOBAL_ACTION_BACK else GLOBAL_ACTION_HOME)
        toast()
    }

    private fun toast() {
        Toast.makeText(this, R.string.blocked_toast, Toast.LENGTH_SHORT).show()
    }

    override fun onInterrupt() = Unit

    companion object {
        private const val IG = "com.instagram.android"
        private const val YT = "com.google.android.youtube"

        // IDs de vistas que indican que estás dentro de Reels / Shorts.
        private val IG_REELS_IDS = listOf(
            "clips_viewer_view_pager",
            "clips_viewer_container",
            "clips_swipe_refresh_container"
        )
        private val YT_SHORTS_IDS = listOf(
            "reel_recycler",
            "reel_player_page_container",
            "shorts_player_container"
        )
    }
}
