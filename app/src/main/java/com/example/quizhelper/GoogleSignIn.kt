package com.example.quizhelper

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CredentialManagerCallback
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import java.util.concurrent.Executor

object GoogleSignIn {

    fun start(
        activity: Activity,
        callback: (FirebaseUser?, String?) -> Unit
    ) {
        val manager = CredentialManager.create(activity)
        val executor = Executor { command ->
            activity.runOnUiThread(command)
        }

        fun requestGoogleAccount(authorizedOnly: Boolean) {
            val option = GetGoogleIdOption.Builder()
                .setServerClientId(
                    activity.getString(R.string.default_web_client_id)
                )
                .setFilterByAuthorizedAccounts(authorizedOnly)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()

            manager.getCredentialAsync(
                activity,
                request,
                null,
                executor,
                object : CredentialManagerCallback<
                    GetCredentialResponse,
                    GetCredentialException
                > {
                    override fun onResult(result: GetCredentialResponse) {
                        try {
                            val credential = result.credential

                            if (
                                credential !is CustomCredential ||
                                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                            ) {
                                callback(null, "Google account credential nahi mila")
                                return
                            }

                            val googleCredential =
                                GoogleIdTokenCredential.createFrom(credential.data)

                            val firebaseCredential =
                                GoogleAuthProvider.getCredential(
                                    googleCredential.idToken,
                                    null
                                )

                            FirebaseAuth.getInstance()
                                .signInWithCredential(firebaseCredential)
                                .addOnCompleteListener(activity) { task ->
                                    if (task.isSuccessful) {
                                        callback(
                                            FirebaseAuth.getInstance().currentUser,
                                            null
                                        )
                                    } else {
                                        callback(
                                            null,
                                            task.exception?.message ?: "Firebase login failed"
                                        )
                                    }
                                }

                        } catch (e: Exception) {
                            callback(null, e.message ?: "Login error")
                        }
                    }

                    override fun onError(e: GetCredentialException) {
                        if (authorizedOnly && e is NoCredentialException) {
                            requestGoogleAccount(false)
                        } else {
                            callback(null, e.message ?: "Google login cancelled or failed")
                        }
                    }
                }
            )
        }

        requestGoogleAccount(true)
    }
}
