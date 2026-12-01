package com.fmna.zebraqln420

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import org.json.JSONObject

/** Keeps one Warehouse create request and its receipt alive across activity recreation. */
class WarehouseIntakeViewModel : ViewModel() {
    data class Submission(
        val input: WarehouseIntakeInput,
        val token: String,
        val result: Result<String>? = null
    )

    private val api = ApiClient()
    private val mutableState = MutableLiveData<Submission?>(null)
    val state: LiveData<Submission?> = mutableState

    fun submit(input: WarehouseIntakeInput, body: JSONObject, token: String) {
        // A receipt must be consumed before another create request can begin.
        if (mutableState.value != null) return
        val submission = Submission(input, token)
        api.token = token
        mutableState.value = submission
        api.request("/MonterreyWareHouse/addwithemail", "POST", body) { result ->
            result.onSuccess { response ->
                val id = extractCreatedId(response)
                val tracking = input.inboundTracking.trim()
                if (id.isNotBlank() || tracking.isBlank()) {
                    complete(submission, Result.success(id))
                } else {
                    // Some responses omit the ID. A lookup failure must never replay the POST.
                    api.get("/MonterreyWareHouse/getsearchedcargodetails?searchTerm=${ApiClient.encode(tracking)}&filter=inboundtracking&pageSize=1&pageIndex=0") { searched ->
                        val row = searched.getOrNull()?.findArray()?.optJSONObject(0)
                        val matches = row?.optStringAny("inboundTracking", "InboundTracking")?.trim() == tracking
                        complete(submission, Result.success(if (matches) row?.optStringAny("id", "Id").orEmpty() else ""))
                    }
                }
            }.onFailure { error ->
                complete(submission, Result.failure(error))
            }
        }
    }

    fun acknowledge() {
        if (mutableState.value?.result != null) mutableState.value = null
    }

    private fun complete(submission: Submission, result: Result<String>) {
        if (mutableState.value === submission) {
            mutableState.value = submission.copy(result = result)
        }
    }

    private fun extractCreatedId(response: JSONObject): String {
        val containers = buildList {
            add(response)
            response.optJSONObjectAny("data", "Data")?.let(::add)
        }
        containers.forEach { container ->
            val entity = container.optJSONObjectAny("newEntity", "NewEntity")
            listOfNotNull(entity, container).forEach { source ->
                listOf("boxId", "BoxId", "boxID", "BoxID", "id", "Id", "ID").forEach { key ->
                    if (source.has(key) && !source.isNull(key)) {
                        source.optString(key).takeIf { it.isNotBlank() }?.let { return it }
                    }
                }
            }
        }
        return ""
    }

    override fun onCleared() {
        api.detachCallbacks()
        super.onCleared()
    }
}
