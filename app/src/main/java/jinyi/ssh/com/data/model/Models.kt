package jinyi.ssh.com.data.model

enum class AuthType {
    PASSWORD,
    PRIVATE_KEY
}

enum class BottomBarStyle {
    OS4_GLASS,
    LIQUID_GLASS,
    FLOATING_CAPSULE,
    CLASSIC_BAR
}

data class HostProfile(
    val id: Long = 0L,
    val name: String,
    val host: String,
    val port: Int = 22,
    val username: String,
    val authType: AuthType = AuthType.PASSWORD,
    val password: String? = null,
    val keyId: Long? = null,
    val note: String = "",
    val lastConnectedAt: Long? = null
)

data class SshKeyProfile(
    val id: Long = 0L,
    val name: String,
    val publicKey: String,
    val hasPrivateKey: Boolean,
    val fingerprint: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class SshKeyMaterial(
    val privateKeyPem: String,
    val publicKey: String,
    val passphrase: String?
)

data class AppearancePreferences(
    val wallpaperUri: String? = null,
    val blurRadius: Float = 24f,
    val glassEnabled: Boolean = true,
    val glassAlpha: Float = 0.22f,
    val colorSchemeMode: String = "System",
    val hideHostAddress: Boolean = false,
    val useOs4Ui: Boolean = true,
    val cardGlass: Boolean = true,
    val bottomBarStyle: BottomBarStyle = BottomBarStyle.OS4_GLASS
)
