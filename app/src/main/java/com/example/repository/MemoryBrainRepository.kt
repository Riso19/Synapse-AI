package com.example.repository

import android.util.Log
import com.example.BuildConfig
import com.example.api.Content
import com.example.api.GenerateContentRequest
import com.example.api.GenerationConfig
import com.example.api.Part
import com.example.api.RetrofitClient
import com.example.data.ChatMessage
import com.example.data.ChatMessageDao
import com.example.data.PersonalMemory
import com.example.data.PersonalMemoryDao
import com.example.data.MemoryLink
import com.example.data.MemoryLinkDao
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@JsonClass(generateAdapter = true)
data class ExtractedMemory(
    val factText: String,
    val category: String,
    val emotionalTone: String = "Neutral"
)

@JsonClass(generateAdapter = true)
data class ExtractionResponse(
    val interactionSentiment: String,
    val memories: List<ExtractedMemory>
)

class MemoryBrainRepository(
    private val chatMessageDao: ChatMessageDao,
    private val personalMemoryDao: PersonalMemoryDao,
    private val memoryLinkDao: MemoryLinkDao
) {
    private val tag = "MemoryBrainRepo"

    val allMessagesFlow: Flow<List<ChatMessage>> = chatMessageDao.getAllMessagesFlow()
    val allMemoriesFlow: Flow<List<PersonalMemory>> = personalMemoryDao.getAllMemoriesFlow()
    val allLinksFlow: Flow<List<MemoryLink>> = memoryLinkDao.getAllLinksFlow()

    suspend fun getMemoriesSnapshot(): List<PersonalMemory> = withContext(Dispatchers.IO) {
        allMemoriesFlow.first()
    }

    suspend fun addManualMemory(text: String, category: String, emotionalTone: String = "Neutral") = withContext(Dispatchers.IO) {
        personalMemoryDao.insertMemory(
            PersonalMemory(
                factText = text,
                category = category,
                isUserAdded = true,
                emotionalTone = emotionalTone
            )
        )
    }

    suspend fun addLink(sourceId: Int, targetId: Int, connectionType: String) = withContext(Dispatchers.IO) {
        memoryLinkDao.insertLink(MemoryLink(sourceId, targetId, connectionType))
    }

    suspend fun deleteLink(sourceId: Int, targetId: Int) = withContext(Dispatchers.IO) {
        memoryLinkDao.deleteLink(MemoryLink(sourceId, targetId))
    }

    suspend fun deleteMemory(memoryId: Int) = withContext(Dispatchers.IO) {
        memoryLinkDao.deleteLinksForMemory(memoryId)
        personalMemoryDao.deleteMemoryById(memoryId)
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        chatMessageDao.clearAllMessages()
    }

    suspend fun clearMemories() = withContext(Dispatchers.IO) {
        memoryLinkDao.clearAllLinks()
        personalMemoryDao.clearAllMemories()
    }

    suspend fun searchMemories(query: String): Flow<List<PersonalMemory>> = withContext(Dispatchers.IO) {
        personalMemoryDao.searchMemories(query)
    }

    /**
     * Sends the message to Gemini and processes memory extraction asynchronously.
     */
    suspend fun sendMessageAndGetReply(userText: String, onStatusUpdate: suspend (String) -> Unit): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            val errorMsg = "API Key not configured. Please add your GEMINI_API_KEY to the Secrets panel."
            chatMessageDao.insertMessage(ChatMessage(text = errorMsg, isUser = false))
            return@withContext errorMsg
        }

        // 1. Save user's message
        chatMessageDao.insertMessage(ChatMessage(text = userText, isUser = true))

        // 2. Fetch all memories to build systemic background context
        val memories = personalMemoryDao.getAllMemoriesFlow().first()
        val memoryContext = if (memories.isEmpty()) {
            "You don't have any memories stored about the user yet. Ask friendly questions to get to know them and remember their tastes, connections, or details!"
        } else {
            "Here are the active facts and thoughts you currently remember perfectly about the user, complete with emotional tones and stored/creation periods:\n" +
                    memories.joinToString("\n") { "- [Category: ${it.category}] [Emotion: ${it.emotionalTone}] [Saved: ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(it.timestamp))}] ${it.factText}" }
        }

        // 3. Build Conversation History (Sending last 12 messages for state continuity)
        val fullHistory = chatMessageDao.getAllMessagesFlow().first()
        val chatHistory = fullHistory
            .filter { !it.isStatusMessage } // Skip AI status and memory-save logs
            .takeLast(12)

        val contents = chatHistory.map { msg ->
            Content(
                parts = listOf(Part(text = msg.text))
            )
        }

        // 4. Set System Instruction for Gemini acting as Personal Memory Brain
        val systemInstruction = Content(
            parts = listOf(
                Part(
                    text = """
                        You are "Synapse AI", a personal memory brain chat bot. You function as the user's secondary human-like memory.
                        You remember details, projects, ideas, preferences, relationships, and goals perfectly.
                        
                        CRITICAL TASK: Use the provided Memory Context to tailor your replies. Converse in a natural, supportive, friendly and conversational manner. Do NOT explicitly list out "Here is what I remember about you:", simply incorporate the memory context organically where relevant.
                        
                        $memoryContext
                        
                        Keep your responses warm, insightful, structured with bullet points or brief sections if necessary, and highly helpful.
                    """.trimIndent()
                )
            )
        )

        // 5. Query Gemini
        val request = GenerateContentRequest(
            contents = contents,
            systemInstruction = systemInstruction,
            generationConfig = GenerationConfig(temperature = 0.7f)
        )

        val botReply = try {
            val response = RetrofitClient.service.generateContent(apiKey, request)
            response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: "I apologize, my synapses missed that thought. Could you say it again?"
        } catch (e: Exception) {
            Log.e(tag, "Error fetching Gemini response", e)
            "Synapse connection error: ${e.message}"
        }

        // 6. Save bot's message
        chatMessageDao.insertMessage(ChatMessage(text = botReply, isUser = false))

        // 7. Perform Memory Extraction (Secondary AI analysis)
        extractAndSaveMemories(userText, botReply, onStatusUpdate)

        return@withContext botReply
    }

    /**
     * Secondary AI Call to examine if new memories should be logged and saved
     */
    private suspend fun extractAndSaveMemories(userText: String, botReply: String, onStatusUpdate: suspend (String) -> Unit) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") return

        val extractionPrompt = """
            You are a memory processor for a personalized brain assistant. Analyze this quick text interaction:
            User: "$userText"
            Assistant: "$botReply"

            1. Identify the general emotional sentiment of the user in this interaction. It MUST be exactly one of: "Happy", "Sad", "Frustrated", "Excited", "Neutral".
            2. Extract ANY long-term or short-term personal facts, preferences, dates, name connections, ideas/goals, or values shared by the user that are worth remembering for their secondary memory brain.
               Categorize each fact into default categories: "People", "Events", "Topics", "Facts", "Miscellaneous" or a custom category.
               Each extracted memory fact should also have its own associated emotionalTone (one of: "Happy", "Sad", "Frustrated", "Excited", "Neutral") reflecting the user's feeling about that fact.

            You MUST return ONLY a JSON object with two fields: "interactionSentiment" and "memories". If no valuable facts are found, return an empty array [] for "memories".
            
            Format:
            {
              "interactionSentiment": "Happy",
              "memories": [
                {
                  "factText": "User loves chocolate chip cookies",
                  "category": "Facts",
                  "emotionalTone": "Happy"
                }
              ]
            }

            Do NOT include markdown formatted code block wrap (like ```json). Respond with pure JSON only.
        """.trimIndent()

        val request = GenerateContentRequest(
            contents = listOf(Content(parts = listOf(Part(text = extractionPrompt)))),
            generationConfig = GenerationConfig(temperature = 0.1f) // low temperature for structured factual outputs
        )

        try {
            val response = RetrofitClient.service.generateContent(apiKey, request)
            val jsonText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text?.trim()
            if (!jsonText.isNullOrEmpty()) {
                val cleanedJson = cleanJsonString(jsonText)
                if (cleanedJson.isNotEmpty() && cleanedJson != "{}") {
                    val adapter = RetrofitClient.rawMoshi.adapter(ExtractionResponse::class.java)
                    val extractionRes = adapter.fromJson(cleanedJson)

                    if (extractionRes != null) {
                        // Update the last user message with analyzed emotional sentiment
                        val fullHistory = chatMessageDao.getAllMessagesFlow().first()
                        val lastUserMsg = fullHistory.findLast { it.isUser }
                        if (lastUserMsg != null) {
                            chatMessageDao.updateMessage(lastUserMsg.copy(emotionalTone = extractionRes.interactionSentiment))
                        }

                        val insertedIds = mutableListOf<Long>()
                        extractionRes.memories.forEach { memory ->
                            // Save to Db with extracted emotional tone
                            val newId = personalMemoryDao.insertMemory(
                                PersonalMemory(
                                    factText = memory.factText,
                                    category = memory.category,
                                    isUserAdded = false,
                                    emotionalTone = memory.emotionalTone
                                )
                            )
                            insertedIds.add(newId)
                            // Trigger real-time status UI indicator
                            onStatusUpdate(memory.factText)
                            // Log a special system message to show memory extracted
                            chatMessageDao.insertMessage(
                                ChatMessage(
                                    text = "🧠 Memory Saved: ${memory.factText} (${memory.category}) [Emotion: ${memory.emotionalTone}]",
                                    isUser = false,
                                    isStatusMessage = true,
                                    emotionalTone = memory.emotionalTone
                                )
                            )
                        }

                        // Auto-connect memories extracted in the same interaction!
                        if (insertedIds.size > 1) {
                            for (i in 0 until insertedIds.size - 1) {
                                for (j in i + 1 until insertedIds.size) {
                                    memoryLinkDao.insertLink(
                                        MemoryLink(
                                            sourceId = insertedIds[i].toInt(),
                                            targetId = insertedIds[j].toInt(),
                                            connectionType = "Co-occurrence"
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(tag, "Failed to analyze/extract memories", e)
        }
    }

    private fun cleanJsonString(raw: String): String {
        return raw.replace("```json", "")
            .replace("```", "")
            .trim()
    }
}
