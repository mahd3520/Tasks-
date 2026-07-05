package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.Priority
import com.example.data.Task
import com.example.data.TaskRepository
import com.example.receiver.NotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TaskUiState(
    val tasks: List<Task> = emptyList(),
    val searchQuery: String = "",
    val filterPriority: Priority? = null,
    val showCompleted: Boolean = true,
    val isLoading: Boolean = true
)

class TaskViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: TaskRepository
    
    private val _searchQuery = MutableStateFlow("")
    private val _filterPriority = MutableStateFlow<Priority?>(null)
    private val _showCompleted = MutableStateFlow(true)
    private val _isLoading = MutableStateFlow(true)

    init {
        val taskDao = AppDatabase.getDatabase(application).taskDao()
        repository = TaskRepository(taskDao)
    }

    val uiState: StateFlow<TaskUiState> = combine(
        repository.allTasks,
        _searchQuery,
        _filterPriority,
        _showCompleted,
        _isLoading
    ) { tasksList, query, priorityFilter, showComp, loading ->
        val filteredTasks = tasksList.filter { task ->
            val matchesQuery = task.title.contains(query, ignoreCase = true) || 
                               task.description.contains(query, ignoreCase = true)
            val matchesPriority = priorityFilter == null || task.priority == priorityFilter
            val matchesCompletion = showComp || !task.isCompleted
            
            matchesQuery && matchesPriority && matchesCompletion
        }
        
        TaskUiState(
            tasks = filteredTasks,
            searchQuery = query,
            filterPriority = priorityFilter,
            showCompleted = showComp,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TaskUiState()
    )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilterPriority(priority: Priority?) {
        _filterPriority.value = priority
    }

    fun setShowCompleted(show: Boolean) {
        _showCompleted.value = show
    }

    fun addTask(title: String, description: String, priority: Priority, dueDate: Long?, enableReminder: Boolean) {
        viewModelScope.launch {
            val task = Task(
                title = title,
                description = description,
                priority = priority,
                dueDate = dueDate,
                isCompleted = false,
                isReminderSet = enableReminder
            )
            val insertedId = repository.insertTask(task)
            if (enableReminder && dueDate != null) {
                val savedTask = task.copy(id = insertedId)
                NotificationHelper.scheduleReminder(getApplication(), savedTask)
            }
        }
    }

    fun updateTask(task: Task) {
        viewModelScope.launch {
            repository.updateTask(task)
            if (task.isReminderSet && !task.isCompleted && task.dueDate != null) {
                NotificationHelper.scheduleReminder(getApplication(), task)
            } else {
                NotificationHelper.cancelReminder(getApplication(), task.id)
            }
        }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch {
            NotificationHelper.cancelReminder(getApplication(), task.id)
            repository.deleteTask(task)
        }
    }
}
