package app.kvetinka.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner

/**
 * App lock using the phone's own screen lock (fingerprint, face, PIN, pattern or password).
 * A stand-in until accounts exist: nothing leaves the phone. Locks on start, and again after
 * Kvetinka has been in the background for more than [GRACE_MS].
 */
object AppLock {
    private const val FILE = "kvetinka_settings"
    private const val KEY = "app_lock"
    private const val GRACE_MS = 60_000L
    const val AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    var enabled by mutableStateOf(false)
        private set
    var locked by mutableStateOf(false)
        private set
    private var backgroundAt = 0L
    private var skipNext = false

    /** Don't lock when coming back from the camera or photo picker that Kvetinka itself opened. */
    fun skipNextLock() { skipNext = true }

    fun load(context: Context) {
        enabled = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY, false)
        locked = enabled
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) { backgroundAt = System.currentTimeMillis() }
            override fun onStart(owner: LifecycleOwner) {
                if (skipNext) { skipNext = false; return }
                if (enabled && backgroundAt > 0 && System.currentTimeMillis() - backgroundAt > GRACE_MS) locked = true
            }
        })
    }

    /** True when the phone has a screen lock or fingerprint/face set up. */
    fun available(context: Context) =
        BiometricManager.from(context).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

    fun setEnabled(context: Context, value: Boolean) {
        enabled = value
        if (!value) locked = false
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply()
    }

    /** Shows the phone's unlock prompt. [onResult] gets true when unlocked. */
    fun prompt(activity: FragmentActivity, title: String, onResult: (Boolean) -> Unit = {}) {
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle("Use your fingerprint, face or screen lock")
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build()
        BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                locked = false
                onResult(true)
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onResult(false)
        }).authenticate(info)
    }
}
