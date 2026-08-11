package jinyi.ssh.com.ui.navigation

sealed class AppRoute(val route: String) {
    data object Hosts : AppRoute("hosts")
    data object Keys : AppRoute("keys")
    data object Settings : AppRoute("settings")
    data object HostEdit : AppRoute("host_edit") {
        fun withId(id: Long?) = if (id == null) "host_edit" else "host_edit?id=$id"
    }
    data object HostDetail : AppRoute("host_detail") {
        fun withHost(id: Long) = "host_detail/$id"
    }
    data object Terminal : AppRoute("terminal") {
        fun withHost(id: Long) = "terminal/$id"
    }
    data object Sftp : AppRoute("sftp") {
        fun withHost(id: Long) = "sftp/$id"
    }
}
