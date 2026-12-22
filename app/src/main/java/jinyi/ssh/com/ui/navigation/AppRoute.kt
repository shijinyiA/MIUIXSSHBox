package jinyi.ssh.com.ui.navigation

import top.yukonga.miuix.kmp.nav.core.NavKey

sealed interface AppRoute : NavKey {
    data object Main : AppRoute
    data class HostDetail(val hostId: Long) : AppRoute
    data class HostEdit(val hostId: Long?) : AppRoute
    data class Terminal(val hostId: Long) : AppRoute
    data class Sftp(val hostId: Long) : AppRoute
}
