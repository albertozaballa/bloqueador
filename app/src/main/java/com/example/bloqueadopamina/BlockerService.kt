package com.example.bloqueadopamina

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast

/**
 * Detecta las pantallas "adictivas" mirando los IDs de las vistas de Instagram y YouTube.
 * IMPORTANTE: Instagram y YouTube cambian estos IDs con las actualizaciones; si algo deja
 * de bloquearse, hay que actualizar las listas de abajo (el modo diagnóstico ayuda a verlos).
 */
class BlockerService : AccessibilityService() {

    private var lastAction = 0L
    private val lastDumps = HashMap<String, Long>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = true
    }

    override fun onUnbind(intent: Intent?): Boolean {
        connected = false
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg != IG && pkg != YT) return

        lastEventPkg = pkg
        lastEventAt = System.currentTimeMillis()

        val root = rootInActiveWindow ?: return

        if (Prefs.get(this, Prefs.DEBUG, false)) dump(root, if (pkg == IG) "ig" else "yt")

        if (System.currentTimeMillis() - lastAction < 600) return

        when (pkg) {
            IG -> handleInstagram(root, event)
            YT -> handleYoutube(root)
        }
    }

    // ---------- Instagram ----------

    private fun handleInstagram(root: AccessibilityNodeInfo, event: AccessibilityEvent) {
        // 1) Reels (pestaña Reels o visor de Reels a pantalla completa)
        if (Prefs.get(this, Prefs.IG_REELS)) {
            val inReelsTab = isTabSelected(root, "clips_tab")
            val inReelsViewer = IG_REELS_IDS.any { has(root, IG, it) }
            if (inReelsTab || inReelsViewer) {
                if (inReelsTab && leaveInstagramTo(root, "Reels de Instagram")) return
                block(back = true, reason = "Reels de Instagram")
                return
            }
        }

        // 2) Inicio: se pueden ver las historias, pero no hacer scroll vertical del feed
        if (Prefs.get(this, Prefs.IG_FEED) &&
            event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED &&
            isScrollingDown(event) &&
            isHome(root)
        ) {
            if (!leaveInstagramTo(root, "Inicio de Instagram")) {
                block(back = false, reason = "Inicio de Instagram")
            }
        }
    }

    private fun isHome(root: AccessibilityNodeInfo): Boolean =
        isTabSelected(root, "feed_tab") || has(root, IG, "reels_tray_container")

    /** true si el usuario desliza hacia abajo en vertical (las historias se mueven en horizontal). */
    private fun isScrollingDown(event: AccessibilityEvent): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            event.scrollDeltaY > 0
        } else {
            event.fromIndex > 0
        }

    /** Intenta llevarte a mensajes o perfil. Devuelve true si lo consiguió. */
    private fun leaveInstagramTo(root: AccessibilityNodeInfo, reason: String): Boolean {
        for (tab in listOf("direct_tab", "profile_tab")) {
            val node = root.findAccessibilityNodeInfosByViewId("$IG:id/$tab").firstOrNull()
            if (node != null && clickNode(node)) {
                markBlocked(reason)
                toast()
                return true
            }
        }
        return false
    }

    // ---------- YouTube ----------

    private fun handleYoutube(root: AccessibilityNodeInfo) {
        if (!Prefs.get(this, Prefs.YT_SHORTS)) return
        if (YT_SHORTS_IDS.any { has(root, YT, it) }) {
            block(back = true, reason = "Shorts de YouTube")
        }
    }

    // ---------- Utilidades ----------

    private fun has(root: AccessibilityNodeInfo, pkg: String, id: String): Boolean =
        root.findAccessibilityNodeInfosByViewId("$pkg:id/$id").isNotEmpty()

    /** Una pestaña cuenta como seleccionada si ella, su padre o algún hijo lo están. */
    private fun isTabSelected(root: AccessibilityNodeInfo, id: String): Boolean =
        root.findAccessibilityNodeInfosByViewId("$IG:id/$id").any { node ->
            node.isSelected ||
                node.parent?.isSelected == true ||
                (0 until node.childCount).any { node.getChild(it)?.isSelected == true }
        }

    private fun clickNode(node: AccessibilityNodeInfo): Boolean {
        var n: AccessibilityNodeInfo? = node
        while (n != null && !n.isClickable) n = n.parent
        return n?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
    }

    private fun markBlocked(reason: String) {
        lastAction = System.currentTimeMillis()
        lastBlockAt = lastAction
        lastBlockReason = reason
    }

    private fun block(back: Boolean, reason: String) {
        markBlocked(reason)
        performGlobalAction(if (back) GLOBAL_ACTION_BACK else GLOBAL_ACTION_HOME)
        toast()
    }

    private fun toast() {
        Toast.makeText(this, R.string.blocked_toast, Toast.LENGTH_SHORT).show()
    }

    /** Modo diagnóstico: guarda solo IDs y estados de las vistas (nunca textos ni contenido). */
    private fun dump(root: AccessibilityNodeInfo, name: String) {
        val now = System.currentTimeMillis()
        if (now - (lastDumps[name] ?: 0L) < 1500) return
        lastDumps[name] = now

        val sb = StringBuilder()
        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || sb.length > 12000) return
            val id = n.viewIdResourceName
            if (id != null) {
                sb.append(" ".repeat(minOf(depth, 20)))
                    .append(id.substringAfter(":id/"))
                    .append(" sel=").append(n.isSelected)
                    .append(" scroll=").append(n.isScrollable)
                    .append(" click=").append(n.isClickable)
                    .append('\n')
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }
        walk(root, 0)
        Prefs.saveDump(this, name, sb.toString())
    }

    override fun onInterrupt() = Unit

    companion object {
        private const val IG = "com.instagram.android"
        private const val YT = "com.google.android.youtube"

        // Estado visible desde la pantalla principal (misma app, mismo proceso).
        @Volatile var connected = false
        @Volatile var lastEventPkg = ""
        @Volatile var lastEventAt = 0L
        @Volatile var lastBlockAt = 0L
        @Volatile var lastBlockReason = ""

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
