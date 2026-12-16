package ntu.ntth.grandsoniq.di

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {

    private const val FIRESTORE_CACHE_SIZE_BYTES = 100L * 1024L * 1024L

    @Provides
    @Singleton
    fun provideFirebaseFirestore(): FirebaseFirestore {
        val db = FirebaseFirestore.getInstance()
        runCatching {
            val cacheSettings = PersistentCacheSettings.newBuilder()
                .setSizeBytes(FIRESTORE_CACHE_SIZE_BYTES)
                .build()
            val settings = FirebaseFirestoreSettings.Builder(db.firestoreSettings)
                .setLocalCacheSettings(cacheSettings)
                .build()
            db.firestoreSettings = settings
        }
        return db
    }

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()
}
