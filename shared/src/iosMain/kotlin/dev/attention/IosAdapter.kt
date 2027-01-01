package dev.attention

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

/** The SwiftUI host and Compose callbacks run on the main thread. Only the host writes state.
 * Keep Kotlin collections and suspend functions out of the Swift protocol. */
interface IosHost {
    fun clock(): Moment
    fun loadState(): String?
    fun saveState(json: String): Boolean
    fun permission(key: String): String
    fun ask(key: String)
    fun choose(key: String)
    fun count(key: String): Int
    fun presentReport(weekly: Boolean)
    fun browse(site: String)
    fun eraseHistory()
}

class IosAdapter(private val host: IosHost) : AttentionPlatform {
    override val isIos = true
    private var state = decodeState(host.loadState())
    override fun read() = state
    override fun moment() = host.clock()

    override fun update(change: (AttentionState) -> AttentionState): AttentionState {
        val next = change(state)
        if (next != state && host.saveState(next.encode())) state = next
        return state
    }

    override fun status(access: Access) = Grant.valueOf(host.permission(access.name))
    override fun request(access: Access) = host.ask(access.name)
    override fun pick(group: Group) = host.choose(group.name)
    override fun selectedCount(group: Group) = host.count(group.name)
    override fun requestPass() = host.choose("PASS")
    override fun showReport(week: Boolean) = host.presentReport(week)
    override fun open(viewer: Viewer) = host.browse(viewer.name)
    override fun deleteHistory() = host.eraseHistory()

    fun activate() { update { it.tick(moment()) } }
    fun startFocus() { update { it.start(moment()) } }
    fun grantPass(identifier: String) { update { it.pass(identifier, moment()) } }
    fun controller(): UIViewController = ComposeUIViewController { AttentionApp(this@IosAdapter) }
}
