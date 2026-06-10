package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ChatMessage
import com.example.data.PersonalMemory
import com.example.data.MemoryLink
import com.example.repository.MemoryBrainRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class AppTab {
    CHAT,
    BRAIN_MEMORIES,
    MEMORY_GRAPH
}

data class UiState(
    val activeTab: AppTab = AppTab.CHAT,
    val chatMessages: List<ChatMessage> = emptyList(),
    val allMemories: List<PersonalMemory> = emptyList(),
    val filteredMemories: List<PersonalMemory> = emptyList(),
    val searchText: String = "",
    val activeFilterCategory: String = "All",
    val activeFilterEmotion: String = "All",
    val activeFilterPeriod: String = "All",
    val isGenerating: Boolean = false,
    val latestExtractedMemory: String? = null,
    val memoryLinks: List<MemoryLink> = emptyList()
)

class MemoryBrainViewModel(private val repository: MemoryBrainRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private val _categoriesFlow = MutableStateFlow<List<String>>(listOf("All", "People", "Events", "Topics", "Facts", "Miscellaneous"))
    val categoriesFlow: StateFlow<List<String>> = _categoriesFlow.asStateFlow()

    val emotionsList = listOf("All", "Happy", "Sad", "Frustrated", "Excited", "Neutral")
    val periodsList = listOf("All", "Today", "This Week", "This Month", "Older")

    init {
        // Collect messages
        viewModelScope.launch {
            repository.allMessagesFlow.collect { messages ->
                _uiState.update { it.copy(chatMessages = messages) }
            }
        }

        // Collect memories to extract dynamic categories list
        viewModelScope.launch {
            repository.allMemoriesFlow.collect { memories ->
                val uniqueDbCats = memories.map { it.category }.distinct()
                val defaults = listOf("People", "Events", "Topics", "Facts", "Miscellaneous")
                val combined = listOf("All") + (defaults + uniqueDbCats).distinct()
                _categoriesFlow.value = combined
            }
        }

        // Collect links
        viewModelScope.launch {
            repository.allLinksFlow.collect { links ->
                _uiState.update { it.copy(memoryLinks = links) }
            }
        }

        // Collect memories & handle dynamic filtering/search
        viewModelScope.launch {
            combine(
                repository.allMemoriesFlow,
                _uiState.map { it.searchText }.distinctUntilChanged(),
                _uiState.map { it.activeFilterCategory }.distinctUntilChanged(),
                _uiState.map { it.activeFilterEmotion }.distinctUntilChanged(),
                _uiState.map { it.activeFilterPeriod }.distinctUntilChanged()
            ) { memories, search, filterCategory, filterEmotion, filterPeriod ->
                var list = memories
                if (search.isNotBlank()) {
                    list = list.filter {
                        it.factText.contains(search, ignoreCase = true) ||
                                it.category.contains(search, ignoreCase = true) ||
                                it.emotionalTone.contains(search, ignoreCase = true)
                    }
                }
                if (filterCategory != "All") {
                    list = list.filter { it.category.equals(filterCategory, ignoreCase = true) }
                }
                if (filterEmotion != "All") {
                    list = list.filter { it.emotionalTone.equals(filterEmotion, ignoreCase = true) }
                }
                if (filterPeriod != "All") {
                    val now = System.currentTimeMillis()
                    val oneDayMs = 24 * 60 * 60 * 1000L
                    val sevenDaysMs = 7 * oneDayMs
                    val thirtyDaysMs = 30 * oneDayMs
                    list = list.filter { memory ->
                        val diff = now - memory.timestamp
                        when (filterPeriod) {
                            "Today" -> diff <= oneDayMs
                            "This Week" -> diff <= sevenDaysMs && diff > oneDayMs
                            "This Month" -> diff <= thirtyDaysMs
                            "Older" -> diff > thirtyDaysMs
                            else -> true
                        }
                    }
                }
                list
            }.collect { filteredList ->
                _uiState.update {
                    it.copy(
                        allMemories = filteredList,
                        filteredMemories = filteredList
                    )
                }
            }
        }
    }

    fun switchTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun updateSearchText(text: String) {
        _uiState.update { it.copy(searchText = text) }
    }

    fun selectFilterCategory(category: String) {
        _uiState.update { it.copy(activeFilterCategory = category) }
    }

    fun selectFilterEmotion(emotion: String) {
        _uiState.update { it.copy(activeFilterEmotion = emotion) }
    }

    fun selectFilterPeriod(period: String) {
        _uiState.update { it.copy(activeFilterPeriod = period) }
    }

    fun sendMessage(text: String) {
        if (text.isBlank()) return
        _uiState.update { it.copy(isGenerating = true) }

        viewModelScope.launch {
            try {
                repository.sendMessageAndGetReply(text) { newlySavedFact ->
                    _uiState.update { it.copy(latestExtractedMemory = newlySavedFact) }
                }
            } catch (e: Exception) {
                // Treated gracefully in repository, but ensure loading turns off
            } finally {
                _uiState.update { it.copy(isGenerating = false) }
            }
        }
    }

    fun dismissSavedMemoryToast() {
        _uiState.update { it.copy(latestExtractedMemory = null) }
    }

    fun addManualMemory(text: String, category: String, emotionalTone: String = "Neutral") {
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.addManualMemory(text, category, emotionalTone)
        }
    }

    fun addMemoryLink(sourceId: Int, targetId: Int, connectionType: String = "Associated") {
        viewModelScope.launch {
            repository.addLink(sourceId, targetId, connectionType)
        }
    }

    fun deleteMemoryLink(sourceId: Int, targetId: Int) {
        viewModelScope.launch {
            repository.deleteLink(sourceId, targetId)
        }
    }

    fun deleteMemory(id: Int) {
        viewModelScope.launch {
            repository.deleteMemory(id)
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearHistory()
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            repository.clearMemories()
        }
    }
}

class MemoryBrainViewModelFactory(private val repository: MemoryBrainRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MemoryBrainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MemoryBrainViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
