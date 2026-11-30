package com.example.multiplatformapplication.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.multiplatformapplication.api.ApiException
import com.example.multiplatformapplication.api.JacpotApi
import com.example.multiplatformapplication.model.NewRequest
import com.example.multiplatformapplication.model.Request
import com.example.multiplatformapplication.model.RequestStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Requests as the server has them. Owner actions call the API first and update the list from its answer. */
class RequestsViewModel(
    private val api: JacpotApi,
) : ViewModel() {
    var requests: List<Request> by mutableStateOf(emptyList())
        private set

    var error: String? by mutableStateOf(null)
        private set

    fun refresh() = call { requests = api.requests() }

    fun create(
        request: NewRequest,
        onDone: () -> Unit,
    ) = call {
        requests = requests + api.createRequest(request)
        onDone()
    }

    fun update(
        id: String,
        request: NewRequest,
        onDone: () -> Unit,
    ) = call {
        replace(api.updateRequest(id, request))
        onDone()
    }

    fun close(id: String) = call { replace(api.setRequestStatus(id, RequestStatus.CLOSED)) }

    fun markFulfilled(id: String) = call { replace(api.setRequestStatus(id, RequestStatus.FULFILLED)) }

    fun delete(id: String) =
        call {
            api.deleteRequest(id)
            requests = requests.filterNot { it.id == id }
        }

    fun dismissError() {
        error = null
    }

    private fun replace(updated: Request) {
        requests = requests.map { if (it.id == updated.id) updated else it }
    }

    private fun call(block: suspend () -> Unit) {
        viewModelScope.launch {
            error = null
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                error = e.message
            } catch (_: Throwable) {
                error = "Could not reach JACpot. Try again."
            }
        }
    }
}
