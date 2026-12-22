package com.focusguard.app.feature.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.focusguard.app.AppContainer
import com.focusguard.app.domain.model.Task
import com.focusguard.app.domain.repository.TaskRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TasksViewModel(private val repository: TaskRepository) : ViewModel() {

    /** null while loading. */
    val tasks: StateFlow<List<Task>?> = repository.observeToday()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(task: Task) {
        viewModelScope.launch { repository.save(task) }
    }

    fun setDone(task: Task, done: Boolean) {
        viewModelScope.launch { repository.setDone(task.id, done) }
    }

    fun delete(task: Task) {
        viewModelScope.launch { repository.delete(task.id) }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { TasksViewModel(container.tasks) }
        }
    }
}
