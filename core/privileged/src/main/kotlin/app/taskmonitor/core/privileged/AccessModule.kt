package app.taskmonitor.core.privileged

import android.content.Context
import app.base.common.ApplicationScope
import app.base.common.IoDispatcher
import app.base.common.JsonStores
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable

/** Root and Shizuku stay off until the user turns them on. */
@Singleton
internal class StoredAccessChoice @Inject constructor(stores: JsonStores) : AccessChoice {

    @Serializable
    data class Allowed(val ways: Set<PrivilegedWay> = emptySet())

    private val store = stores.create("privileged-access", Allowed.serializer(), Allowed())

    override suspend fun isAllowed(way: PrivilegedWay): Boolean = way in store.data.first().ways

    override suspend fun setAllowed(way: PrivilegedWay, isAllowed: Boolean) {
        store.updateData { if (isAllowed) Allowed(it.ways + way) else Allowed(it.ways - way) }
    }
}

@Module
@InstallIn(SingletonComponent::class)
internal object AccessModule {

    @Provides
    @Singleton
    fun access(
        @ApplicationContext context: Context,
        choice: StoredAccessChoice,
        @ApplicationScope scope: CoroutineScope,
        @IoDispatcher io: CoroutineDispatcher,
    ) = PrivilegedAccess(context, choice, scope, io)

    @Provides
    fun door(access: PrivilegedAccess): PrivilegedDoor = access
}
