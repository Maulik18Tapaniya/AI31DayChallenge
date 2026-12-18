package com.oldsoul.aichat.ui.yaad

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "notes")
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: String,          // bill, invite, whiteboard, handwritten, other
    val title: String,
    val text: String,          // everything readable in the photo
    val date: String?,         // "2026-12-18", or null if the photo doesn't say
    val amount: Double?,
    val todos: String,         // one per line
    val photoPath: String?,
    val createdAt: Long = System.currentTimeMillis(),
)

@Dao
interface NoteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: Note): Long

    @Query("SELECT * FROM notes ORDER BY createdAt DESC")
    fun all(): Flow<List<Note>>

    @Query("SELECT * FROM notes")
    suspend fun list(): List<Note>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun byId(id: Long): Note?
}

@Database(entities = [Note::class], version = 1, exportSchema = false)
abstract class NotesDb : RoomDatabase() {
    abstract fun notes(): NoteDao
}

fun openNotesDb(context: Context): NotesDb =
    Room.databaseBuilder(context, NotesDb::class.java, "notes.db").build()
