package me.yuuhi39.shiika.data

interface PrivacyConsentManager {
    val consented: Boolean
    fun setConsent(allowed: Boolean)

    fun <T> withConsent(action: () -> T): T {
        check(consented) { "Privacy consent required" }
        return action()
    }
}

// No networking or device identifiers in Phase 0.5. Every process starts closed.
class LocalPrivacyConsentManager : PrivacyConsentManager {
    @Volatile
    override var consented = false
        private set

    override fun setConsent(allowed: Boolean) {
        consented = allowed
    }
}
