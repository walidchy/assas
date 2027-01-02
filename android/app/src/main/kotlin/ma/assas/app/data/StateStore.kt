package ma.assas.app.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import ma.assas.core.state.AssasState
import ma.assas.core.state.PinResult
import ma.assas.core.state.tryPin
import ma.assas.core.state.tryRescue
import java.io.InputStream
import java.io.OutputStream

private object AssasStateSerializer : Serializer<AssasState> {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override val defaultValue = AssasState()

    override suspend fun readFrom(input: InputStream): AssasState = try {
        json.decodeFromString(AssasState.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Unreadable Assas state", e)
    }

    override suspend fun writeTo(t: AssasState, output: OutputStream) {
        output.write(json.encodeToString(AssasState.serializer(), t).encodeToByteArray())
    }
}

/**
 * The single source of truth, kept in one JSON file in the app's private storage.
 * Nothing in it ever leaves the phone.
 */
class StateStore(context: Context, scope: CoroutineScope) {

    private val dataStore: DataStore<AssasState> = DataStoreFactory.create(
        serializer = AssasStateSerializer,
        corruptionHandler = ReplaceFileCorruptionHandler { AssasState() },
        scope = scope + Dispatchers.IO,
        produceFile = { context.dataStoreFile("assas_state.json") },
    )

    private val cache = MutableStateFlow(AssasState())

    /** Latest known state, readable without suspending (the accessibility service needs that). */
    val state: StateFlow<AssasState> = cache.asStateFlow()

    /** State as read from disk: the first value is the real one, never the placeholder. */
    val loaded: Flow<AssasState> = dataStore.data

    init {
        scope.launch { dataStore.data.collect { cache.value = it } }
    }

    suspend fun update(transform: (AssasState) -> AssasState): AssasState {
        val next = dataStore.updateData(transform)
        // Publish at once: the service may be asked about the new state before the flow re-emits.
        cache.value = next
        return next
    }
}

/** Checks a typed code and remembers the outcome. */
suspend fun StateStore.checkPin(typed: String, nowMs: Long, openSession: Boolean = true): PinResult =
    check { it.tryPin(typed, nowMs, openSession) }

/** The same for the rescue code. */
suspend fun StateStore.checkRescue(typed: String, nowMs: Long): PinResult = check { it.tryRescue(typed, nowMs) }

/**
 * The store runs its changes where it is called from, and the hash is slow on purpose,
 * so this keeps it off the main thread.
 */
private suspend fun StateStore.check(attempt: (AssasState) -> Pair<AssasState, PinResult>): PinResult =
    withContext(Dispatchers.Default) {
        var verdict: PinResult = PinResult.Wrong
        update { state ->
            val (next, result) = attempt(state)
            verdict = result
            next
        }
        verdict
    }
