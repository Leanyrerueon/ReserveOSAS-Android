package com.ucc.reserveosas.dashboard

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ucc.reserveosas.Outcome
import com.ucc.reserveosas.apiCall
import com.ucc.reserveosas.model.Dashboard
import kotlinx.coroutines.launch

/** Home (Phase 2b): the website's Dashboard, from GET dashboard. */
class DashboardViewModel : ViewModel() {
    var data by mutableStateOf<Dashboard?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** Super Admin: the campus picked for the two lists (null = all campuses). */
    var recentCampus by mutableStateOf<Int?>(null)
        private set

    fun load() {
        if (loading) return
        loading = true
        viewModelScope.launch {
            when (val r = apiCall { dashboard(recentCampus) }) {
                is Outcome.Ok -> { data = r.data; error = null }
                is Outcome.Fail -> error = r.message
            }
            loading = false
        }
    }

    fun selectCampus(id: Int?) {
        recentCampus = id
        loading = false
        load()
    }

    fun reset() {
        data = null
        error = null
        recentCampus = null
        loading = false
    }
}
