package me.yuuhi39.shiika.data

interface PrivacyConsentManager {
    val consented: Boolean
    fun isConsented(): Boolean = consented
    fun setConsent(allowed: Boolean)

    fun <T> withConsent(action: () -> T): T {
        check(consented) { "Privacy consent required" }
        return action()
    }
}

// Consent is process-local. Every cold start begins with the gate closed.
class LocalPrivacyConsentManager : PrivacyConsentManager {
    @Volatile
    override var consented = false
        private set

    override fun setConsent(allowed: Boolean) {
        consented = allowed
    }
}
