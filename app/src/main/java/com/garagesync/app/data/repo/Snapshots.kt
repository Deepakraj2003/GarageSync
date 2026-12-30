package com.garagesync.app.data.repo

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.retryWhen

/**
 * Emits from the local cache straight away, even offline, then again when the server
 * confirms, which is a metadata-only change that has to be asked for explicitly.
 *
 * A vehicle just added or joined shows up locally before the server knows this user is a
 * member, so its entries are refused at first. Trying again shortly after gets through.
 */
fun <T> Query.asFlow(map: (DocumentSnapshot) -> T): Flow<List<T>> = callbackFlow {
    val registration = addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
        if (error != null) {
            close(error)
        } else {
            trySend(snapshot?.documents.orEmpty().map(map))
        }
    }
    awaitClose { registration.remove() }
}.retryWhen { cause, attempt ->
    val refused = cause is FirebaseFirestoreException && cause.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
    if (refused && attempt < 5) delay((attempt + 1) * 500)
    refused && attempt < 5
}
