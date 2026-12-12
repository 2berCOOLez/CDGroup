package com.example.cdgroup.data

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/** Requests belong to the current account and must not repopulate state after reset. */
abstract class SessionViewModel : ViewModel() {
    protected var dataScope: CoroutineScope = newDataScope()
        private set

    private fun newDataScope() = CoroutineScope(
        viewModelScope.coroutineContext + SupervisorJob(viewModelScope.coroutineContext[Job])
    )

    protected fun cancelRequests() {
        dataScope.cancel()
        dataScope = newDataScope()
    }
}
