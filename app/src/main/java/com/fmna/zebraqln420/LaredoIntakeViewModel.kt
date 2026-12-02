package com.fmna.zebraqln420

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import org.json.JSONObject

/** Owns the create request across form rebuilds and Android activity recreation. */
class LaredoIntakeViewModel : ViewModel() {
    data class Request(
        val body: JSONObject,
        val desi: Double,
        val tracking: String,
        val token: String,
        val force: Boolean = false
    )
    private val api = ApiClient()
    private val mutableState = MutableLiveData<SingleSubmission.Receipt<Request, JSONObject>?>(null)
    val state: LiveData<SingleSubmission.Receipt<Request, JSONObject>?> = mutableState
    private val submission = SingleSubmission<Request, JSONObject>(
        send = { request, complete ->
            api.token = request.token
            val body = JSONObject(request.body.toString())
            if (request.force) body.put("forceAdd", true)
            api.request("/LaredoWarehouse/addpackagewarehouse", "POST", body, complete)
        },
        changed = { publish() }
    )

    private fun publish() { mutableState.value = submission.receipt }
    fun submit(request: Request) = submission.submit(request)
    fun acknowledge() = submission.acknowledge()

    override fun onCleared() {
        api.detachCallbacks()
        super.onCleared()
    }
}
