package com.garagesync.app.data.repo

import android.app.Activity
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.userProfileChangeRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

data class PhoneCode(val phone: String, val verificationId: String, val resendToken: PhoneAuthProvider.ForceResendingToken)

class AuthRepository(private val auth: FirebaseAuth) {

    val currentUser: FirebaseUser? get() = auth.currentUser

    val authState: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun signIn(email: String, password: String): Result<Unit> = runCatching {
        auth.signInWithEmailAndPassword(email, password).await()
        Unit
    }

    suspend fun signUp(email: String, password: String): Result<Unit> = runCatching {
        auth.createUserWithEmailAndPassword(email, password).await()
        Unit
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> = runCatching {
        auth.sendPasswordResetEmail(email).await()
        Unit
    }

    /** [onVerified] can fire instead of, or after, [onCodeSent] when the phone reads the SMS by itself. */
    fun requestPhoneCode(
        activity: Activity,
        phone: String,
        resendToken: PhoneAuthProvider.ForceResendingToken?,
        onCodeSent: (PhoneCode) -> Unit,
        onVerified: (PhoneAuthCredential) -> Unit,
        onFailed: (Exception) -> Unit,
    ) {
        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onCodeSent(id: String, token: PhoneAuthProvider.ForceResendingToken) = onCodeSent(PhoneCode(phone, id, token))
            override fun onVerificationCompleted(credential: PhoneAuthCredential) = onVerified(credential)
            override fun onVerificationFailed(error: FirebaseException) = onFailed(error)
        }
        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(phone).setTimeout(60L, TimeUnit.SECONDS).setActivity(activity).setCallbacks(callbacks)
        if (resendToken != null) options.setForceResendingToken(resendToken)
        PhoneAuthProvider.verifyPhoneNumber(options.build())
    }

    suspend fun signIn(credential: PhoneAuthCredential): Result<Unit> = runCatching {
        auth.signInWithCredential(credential).await()
        Unit
    }

    suspend fun setDisplayName(name: String): Result<Unit> = runCatching {
        auth.currentUser!!.updateProfile(userProfileChangeRequest { displayName = name }).await()
        Unit
    }

    fun signOut() = auth.signOut()
}
