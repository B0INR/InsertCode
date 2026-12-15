package auth

import android.content.Context
import androidx.credentials.*
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.appnombre_grupox.BuildConfig
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.suspendCancellableCoroutine
import repository.IdentidadGoogle
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object GoogleLogin {
    private suspend fun <T : Any> Task<T>.esperar(): T = suspendCancellableCoroutine { c ->
        addOnCompleteListener { t ->
            if (!c.isActive) return@addOnCompleteListener
            val resultado = if (t.isSuccessful) t.result else null
            if (resultado != null) c.resume(resultado)
            else c.resumeWithException(t.exception ?: IllegalStateException("Google no completó el acceso."))
        }
    }

    suspend fun iniciarSesion(context: Context): IdentidadGoogle {
        check(BuildConfig.CON_GOOGLE) {
            "Esta instalación se compiló sin Firebase. Usa la copia AndroidStudio con app/google-services.json y vuelve a ejecutar la app."
        }
        val web = BuildConfig.GOOGLE_WEB_CLIENT_ID
        check(web.isNotBlank()) {
            "Falta el cliente web de Google. Activa Google en Firebase y descarga la configuración actualizada."
        }
        val opcion = GetSignInWithGoogleOption.Builder(web).build()
        val solicitud = GetCredentialRequest.Builder().addCredentialOption(opcion).build()
        val credencial = try {
            CredentialManager.create(context).getCredential(context, solicitud).credential
        } catch (_: NoCredentialException) {
            error("Abre Play Store dentro del emulador, agrega una cuenta de prueba y comprueba la firma SHA-1.")
        } catch (_: GetCredentialCancellationException) {
            error("Se canceló la selección de cuenta.")
        }
        check(credencial is CustomCredential && credencial.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "No se recibió una credencial válida."
        }
        val token = GoogleIdTokenCredential.createFrom(credencial.data).idToken
        val resultado = FirebaseAuth.getInstance()
            .signInWithCredential(GoogleAuthProvider.getCredential(token, null)).esperar()
        val user = checkNotNull(resultado.user)
        return IdentidadGoogle(checkNotNull(user.email), user.displayName ?: "Usuario Google",
            checkNotNull(user.getIdToken(false).esperar().token))
    }

    suspend fun cerrar(context: Context) {
        if (!BuildConfig.CON_GOOGLE) return
        runCatching { FirebaseAuth.getInstance().signOut() }
        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
    }
}
