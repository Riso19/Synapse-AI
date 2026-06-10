package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "chat_messages")
data class ChatMessage(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
    val isStatusMessage: Boolean = false, // e.g. "🧠 Extracted new memory..."
    val emotionalTone: String = "Neutral" // "Happy", "Sad", "Frustrated", "Excited", "Neutral"
)

@Entity(tableName = "personal_memories")
data class PersonalMemory(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val factText: String,
    val category: String, // e.g., "People", "Events", "Topics", "Facts", "Miscellaneous" or custom
    val timestamp: Long = System.currentTimeMillis(),
    val isUserAdded: Boolean = false,
    val emotionalTone: String = "Neutral" // "Happy", "Sad", "Frustrated", "Excited", "Neutral"
)

@Entity(tableName = "memory_links", primaryKeys = ["sourceId", "targetId"])
data class MemoryLink(
    val sourceId: Int,
    val targetId: Int,
    val connectionType: String = "Associated" // e.g. "Triggers", "Leads to", "Related", "Belongs to", etc.
)

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun getAllMessagesFlow(): Flow<List<ChatMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessage)

    @Update
    suspend fun updateMessage(message: ChatMessage)

    @Query("DELETE FROM chat_messages")
    suspend fun clearAllMessages()
}

@Dao
interface PersonalMemoryDao {
    @Query("SELECT * FROM personal_memories ORDER BY timestamp DESC")
    fun getAllMemoriesFlow(): Flow<List<PersonalMemory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: PersonalMemory): Long

    @Update
    suspend fun updateMemory(memory: PersonalMemory)

    @Delete
    suspend fun deleteMemory(memory: PersonalMemory)

    @Query("DELETE FROM personal_memories WHERE id = :id")
    suspend fun deleteMemoryById(id: Int)

    @Query("DELETE FROM personal_memories")
    suspend fun clearAllMemories()

    @Query("SELECT * FROM personal_memories WHERE factText LIKE '%' || :query || '%' OR category LIKE '%' || :query || '%'")
    fun searchMemories(query: String): Flow<List<PersonalMemory>>
}

@Dao
interface MemoryLinkDao {
    @Query("SELECT * FROM memory_links")
    fun getAllLinksFlow(): Flow<List<MemoryLink>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLink(link: MemoryLink)

    @Delete
    suspend fun deleteLink(link: MemoryLink)

    @Query("DELETE FROM memory_links WHERE sourceId = :memoryId OR targetId = :memoryId")
    suspend fun deleteLinksForMemory(memoryId: Int)

    @Query("DELETE FROM memory_links")
    suspend fun clearAllLinks()
}

@Database(entities = [ChatMessage::class, PersonalMemory::class, MemoryLink::class], version = 3, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun personalMemoryDao(): PersonalMemoryDao
    abstract fun memoryLinkDao(): MemoryLinkDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: android.content.Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "memory_brain_database"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
