package com.example.cdgroup.ui.navigation

/** Coordinates platform Back handlers with the browser's asynchronous history traversal. */
class BrowserBackNavigation(
    initialDepth: Int = 0,
    private val push: (depth: Int) -> Unit,
    private val goBack: (steps: Int) -> Unit,
    private val schedule: (() -> Unit) -> Unit
) {
    private data class Handler(val enabled: Boolean, val callback: () -> Unit)
    private val handlers = linkedMapOf<Int, Handler>()
    private var nextId = 0
    private var depth = initialDepth
    private var traversalTarget: Int? = null
    private var scheduled = false

    fun register(): Int = nextId++.also { handlers[it] = Handler(false) {} }

    fun update(id: Int, enabled: Boolean, callback: () -> Unit) {
        if (id !in handlers) return
        handlers[id] = Handler(enabled, callback)
        reconcileLater()
    }

    fun unregister(id: Int) {
        handlers.remove(id)
        reconcileLater()
    }

    fun onHistoryChanged(targetDepth: Int) {
        val backwards = targetDepth < depth
        depth = targetDepth
        val programmatic = traversalTarget == targetDepth
        traversalTarget = null
        if (!programmatic && backwards) {
            handlers.values.lastOrNull { it.enabled }?.callback?.invoke()
        }
        reconcileLater()
    }

    private fun reconcileLater() {
        if (scheduled) return
        scheduled = true
        schedule {
            scheduled = false
            if (traversalTarget == null) {
                val target = handlers.values.count { it.enabled }
                when {
                    target > depth -> while (depth < target) push(++depth)
                    target < depth -> {
                        traversalTarget = target
                        goBack(depth - target)
                    }
                }
            }
        }
    }
}
