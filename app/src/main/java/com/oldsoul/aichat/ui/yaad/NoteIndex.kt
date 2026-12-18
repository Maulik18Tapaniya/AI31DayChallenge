package com.oldsoul.aichat.ui.yaad

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.oldsoul.aichat.AIChatApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

fun chunkText(text: String, maxChars: Int = 600, overlap: Int = 100): List<String> {
    val clean = text.trim()
    val chunks = mutableListOf<String>()
    var start = 0
    while (start < clean.length) {
        var end = minOf(start + maxChars, clean.length)
        if (end < clean.length) {
            val window = clean.substring(start, end)
            val cut = listOf("\n\n", "\n", ". ", " ")
                .map { window.lastIndexOf(it) }
                .firstOrNull { it > maxChars / 2 }
            if (cut != null) end = start + cut + 1
        }
        chunks += clean.substring(start, end).trim()
        if (end == clean.length) break
        val back = clean.indexOf(' ', (end - overlap).coerceAtLeast(0))
        start = if (back in 0 until end - 1) back + 1 else end
    }
    return chunks.filter { it.isNotEmpty() }
}

@Entity(tableName = "chunks", indices = [Index("noteId")])
class Chunk(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long,
    val text: String,
    val vector: ByteArray,
    val modelId: String,
)

@Dao
interface ChunkDao {
    @Insert
    suspend fun insert(chunks: List<Chunk>)

    @Query("DELETE FROM chunks WHERE noteId = :noteId")
    suspend fun deleteNote(noteId: Long)

    @Query("DELETE FROM chunks WHERE modelId != :modelId")
    suspend fun deleteOtherModels(modelId: String)

    @Query("SELECT DISTINCT noteId FROM chunks")
    suspend fun indexedNotes(): List<Long>

    @Query("SELECT * FROM chunks")
    suspend fun all(): List<Chunk>

    @Transaction
    suspend fun replace(noteId: Long, chunks: List<Chunk>) {
        deleteNote(noteId)
        insert(chunks)
    }
}

@Database(entities = [Chunk::class], version = 1, exportSchema = false)
abstract class IndexDb : RoomDatabase() {
    abstract fun chunks(): ChunkDao
}

fun FloatArray.toBytes(): ByteArray =
    ByteBuffer.allocate(size * 4).order(ByteOrder.LITTLE_ENDIAN)
        .also { it.asFloatBuffer().put(this) }.array()

fun ByteArray.toFloats(): FloatArray =
    FloatArray(size / 4).also {
        ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(it)
    }

class NoteIndex(
    private val notes: NoteDao,
    private val chunks: ChunkDao,
    private val embedder: Embedder
) {

    data class Hit(val noteId: Long, val text: String, val cosine: Float, val words: Int)

    private val smallWords = (
        "the and for are was what when where which who how does did can you your " +
            "have has this that with from about there"
        ).split(" ").toSet()

    suspend fun add(note: Note) {
        val rows = chunkText("${note.title}\n${note.text}\n${note.todos}").map { piece ->
            Chunk(
                noteId = note.id,
                text = piece,
                vector = embedder.forDocument(note.title, piece).toBytes(),
                modelId = embedder.modelId,
            )
        }
        chunks.replace(note.id, rows)
    }

    /** Index every note that isn't indexed yet. Safe to run again and again. */
    suspend fun catchUp() {
        chunks.deleteOtherModels(embedder.modelId)
        val done = chunks.indexedNotes().toSet()
        notes.list().filter { it.id !in done }.forEach { add(it) }
    }

    private suspend fun score(query: String): List<Hit> = withContext(Dispatchers.Default) {
        val q = embedder.forQuery(query)
        val words = query.lowercase()
            .split(Regex("[^\\p{L}\\p{M}\\p{N}]+"))
            .filter { it.length > 2 && it !in smallWords }
            .toSet()
        chunks.all().map { c ->
            val text = c.text.lowercase()
            Hit(c.noteId, c.text, dot(q, c.vector.toFloats()), words.count { it in text })
        }
    }

    suspend fun byMeaning(query: String, k: Int = 5): List<Hit> =
        score(query).sortedByDescending { it.cosine }.take(k)

    suspend fun byWords(query: String, k: Int = 5): List<Hit> =
        score(query).filter { it.words > 0 }.sortedByDescending { it.words }.take(k)

    suspend fun search(query: String, k: Int = 5): List<Hit> {
        val hits = score(query)
        val meaning = hits.sortedByDescending { it.cosine }.take(20)
        val words = hits.filter { it.words > 0 }.sortedByDescending { it.words }.take(20)
        val points = HashMap<Hit, Double>()
        for (list in listOf(meaning, words)) {
            list.forEachIndexed { place, hit ->
                points.merge(hit, 1.0 / (60 + place + 1), Double::plus)
            }
        }
        return points.entries.sortedByDescending { it.value }.take(k).map { it.key }
    }
}

object Yaad {
    private lateinit var app: Context

    fun init(context: Context) {
        app = context.applicationContext
    }

    val notes: NoteDao by lazy {
        (app as? AIChatApplication)?.notesDb?.notes() ?: openNotesDb(app).notes()
    }

    val embedder: Embedder by lazy {
        Embedder(
            File(app.getExternalFilesDir(null), "embeddinggemma-2-text-270m.litertlm"),
            app.cacheDir
        )
    }

    val index: NoteIndex by lazy {
        val db = Room.databaseBuilder(app, IndexDb::class.java, "index.db").build()
        NoteIndex(notes, db.chunks(), embedder)
    }
}

class IndexWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        Yaad.init(applicationContext)
        Yaad.index.catchUp()
        return Result.success()
    }
}

fun indexSoon(context: Context) {
    WorkManager.getInstance(context).enqueueUniqueWork(
        "index",
        ExistingWorkPolicy.APPEND_OR_REPLACE,
        OneTimeWorkRequestBuilder<IndexWorker>().build()
    )
}

fun isIndexingFlow(context: Context): Flow<Boolean> =
    WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow("index").map { infos ->
        infos.any { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED }
    }

data class Probe(val question: String, val noteId: Long)

/** How many questions had the right note in the top 5? */
suspend fun recallAt5(
    probes: List<Probe>,
    search: suspend (String) -> List<NoteIndex.Hit>
): Float {
    if (probes.isEmpty()) return 0f
    val found = probes.count { p -> search(p.question).take(5).any { it.noteId == p.noteId } }
    return found.toFloat() / probes.size
}

suspend fun compareSearches(probes: List<Probe>) {
    println("words:   ${recallAt5(probes) { Yaad.index.byWords(it) }}")
    println("meaning: ${recallAt5(probes) { Yaad.index.byMeaning(it) }}")
    println("hybrid:  ${recallAt5(probes) { Yaad.index.search(it) }}")
}
