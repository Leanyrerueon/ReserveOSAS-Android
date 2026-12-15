package com.ucc.reserveosas.notifications

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ucc.reserveosas.Outcome
import com.ucc.reserveosas.apiCall
import com.ucc.reserveosas.model.BinItem
import com.ucc.reserveosas.model.NoticeItem
import com.ucc.reserveosas.model.NotificationCounts
import com.ucc.reserveosas.model.NotificationItem
import com.ucc.reserveosas.model.NotificationTarget
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Screen 5: notifications (with the recycle bin) and Updates & Notices, same as the website's.
 * [unread] and [unreadNotices] feed the Home badges (MainActivity passes them to the session).
 */
class NotificationsViewModel : ViewModel() {

    /** Latest unread counts from the server; null until a call returns them. */
    var unread by mutableStateOf<Int?>(null)
        private set
    var unreadNotices by mutableStateOf<Int?>(null)
        private set
    var inBin by mutableStateOf<Int?>(null)
        private set

    var message by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    /** An action that is running ("read-all", "clear-all", "restore-all", "empty-bin", or "<kind>:<id>"). */
    var busy by mutableStateOf<String?>(null)
        private set

    fun clearMessages() {
        message = null
        error = null
    }

    fun showError(text: String) {
        error = text
    }

    private fun applyCounts(c: NotificationCounts) {
        c.unread?.let { unread = it }
        c.in_bin?.let { inBin = it }
    }

    // ---------- Notifications ----------
    var items by mutableStateOf<List<NotificationItem>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var listError by mutableStateOf<String?>(null)
        private set
    private var page = 0
    private var totalPages = 1
    private var listJob: Job? = null

    val hasMore: Boolean get() = page < totalPages

    fun reload(pull: Boolean = false) {
        listJob?.cancel()
        listJob = viewModelScope.launch {
            if (pull) refreshing = true else loading = true
            listError = null
            when (val r = apiCall { notifications(1, PER_PAGE) }) {
                is Outcome.Ok -> {
                    items = r.data.items.orEmpty()
                    page = r.data.page
                    totalPages = r.data.total_pages
                    r.data.unread?.let { unread = it }
                }
                is Outcome.Fail -> listError = r.message
            }
            loading = false
            refreshing = false
        }
    }

    fun loadMore() {
        if (loading || loadingMore || refreshing || !hasMore || listError != null) return
        loadingMore = true
        listJob = viewModelScope.launch {
            when (val r = apiCall { notifications(page + 1, PER_PAGE) }) {
                is Outcome.Ok -> {
                    val seen = items.map { it.id }.toSet()
                    items = items + r.data.items.orEmpty().filter { it.id !in seen }
                    page = r.data.page
                    totalPages = r.data.total_pages
                    r.data.unread?.let { unread = it }
                }
                is Outcome.Fail -> listError = r.message
            }
            loadingMore = false
        }
    }

    /** Marks one as read (when tapped). Quiet: the list updates at once, errors are ignored. */
    fun markRead(item: NotificationItem) {
        if (item.is_read) return
        items = items.map { if (it.id == item.id) it.copy(is_read = true) else it }
        unread = unread?.let { (it - 1).coerceAtLeast(0) }
        viewModelScope.launch {
            val r = apiCall { markNotificationRead(NotificationTarget(id = item.id)) }
            if (r is Outcome.Ok) applyCounts(r.data)
        }
    }

    fun markAllRead() = action("read-all") {
        when (val r = apiCall { markNotificationRead(NotificationTarget(all = true)) }) {
            is Outcome.Ok -> {
                applyCounts(r.data)
                items = items.map { it.copy(is_read = true) }
            }
            is Outcome.Fail -> error = r.message
        }
    }

    /** Moves one to the recycle bin. */
    fun delete(item: NotificationItem) = action("delete:${item.id}") {
        when (val r = apiCall { deleteNotification(NotificationTarget(id = item.id)) }) {
            is Outcome.Ok -> {
                applyCounts(r.data)
                items = items.filterNot { it.id == item.id }
                message = "Moved to the recycle bin (kept ${r.data.bin_days ?: 30} days)."
                binStale = true
            }
            is Outcome.Fail -> error = r.message
        }
    }

    /** Moves every notification to the recycle bin. */
    fun deleteAll() = action("clear-all") {
        when (val r = apiCall { deleteNotification(NotificationTarget(all = true)) }) {
            is Outcome.Ok -> {
                applyCounts(r.data)
                items = emptyList()
                page = 1; totalPages = 1
                message = "All notifications were moved to the recycle bin (kept ${r.data.bin_days ?: 30} days)."
                binStale = true
            }
            is Outcome.Fail -> error = r.message
        }
    }

    // ---------- Recycle bin ----------
    var binItems by mutableStateOf<List<BinItem>>(emptyList())
        private set
    var binDays by mutableStateOf(30)
        private set
    var binLoading by mutableStateOf(false)
        private set
    var binError by mutableStateOf<String?>(null)
        private set
    private var binPage = 0
    private var binTotalPages = 1
    private var binLoaded = false
    private var binStale = false
    private var restoredSomething = false

    val binHasMore: Boolean get() = binPage < binTotalPages

    fun openBin() {
        if (!binLoaded || binStale) reloadBin()
    }

    fun reloadBin() {
        if (binLoading) return
        binLoading = true
        binError = null
        binStale = false
        viewModelScope.launch {
            when (val r = apiCall { notificationBin(1, PER_PAGE) }) {
                is Outcome.Ok -> {
                    binItems = r.data.items.orEmpty()
                    binDays = r.data.bin_days ?: 30
                    binPage = r.data.page
                    binTotalPages = r.data.total_pages
                    inBin = r.data.total
                    binLoaded = true
                }
                is Outcome.Fail -> binError = r.message
            }
            binLoading = false
        }
    }

    fun loadMoreBin() {
        if (binLoading || !binHasMore || binError != null) return
        binLoading = true
        viewModelScope.launch {
            when (val r = apiCall { notificationBin(binPage + 1, PER_PAGE) }) {
                is Outcome.Ok -> {
                    val seen = binItems.map { it.id }.toSet()
                    binItems = binItems + r.data.items.orEmpty().filter { it.id !in seen }
                    binPage = r.data.page
                    binTotalPages = r.data.total_pages
                }
                is Outcome.Fail -> binError = r.message
            }
            binLoading = false
        }
    }

    fun restore(item: BinItem) = action("restore:${item.id}") {
        when (val r = apiCall { restoreNotification(NotificationTarget(id = item.id)) }) {
            is Outcome.Ok -> {
                applyCounts(r.data)
                binItems = binItems.filterNot { it.id == item.id }
                restoredSomething = true
                message = "Restored to your notifications."
            }
            is Outcome.Fail -> error = r.message
        }
    }

    fun restoreAll() = action("restore-all") {
        when (val r = apiCall { restoreNotification(NotificationTarget(all = true)) }) {
            is Outcome.Ok -> {
                applyCounts(r.data)
                binItems = emptyList()
                restoredSomething = true
                message = "Everything in the recycle bin was restored."
            }
            is Outcome.Fail -> error = r.message
        }
    }

    /** Deletes one for good. */
    fun purge(item: BinItem) = action("purge:${item.id}") {
        when (val r = apiCall { purgeNotification(NotificationTarget(id = item.id)) }) {
            is Outcome.Ok -> {
                applyCounts(r.data)
                binItems = binItems.filterNot { it.id == item.id }
            }
            is Outcome.Fail -> error = r.message
        }
    }

    fun emptyBin() = action("empty-bin") {
        when (val r = apiCall { purgeNotification(NotificationTarget(all = true)) }) {
            is Outcome.Ok -> {
                applyCounts(r.data)
                binItems = emptyList()
                message = "The recycle bin is empty."
            }
            is Outcome.Fail -> error = r.message
        }
    }

    /** Leaving the bin: if something was restored, the notifications list needs reloading. */
    fun leaveBin() {
        if (restoredSomething) {
            restoredSomething = false
            reload()
        }
    }

    // ---------- Updates & notices ----------
    var notices by mutableStateOf<List<NoticeItem>>(emptyList())
        private set
    var noticesLoading by mutableStateOf(false)
        private set
    var noticesError by mutableStateOf<String?>(null)
        private set

    /** GET notices; the server marks them read, so the badge goes to 0. */
    fun loadNotices() {
        if (noticesLoading) return
        noticesLoading = true
        noticesError = null
        viewModelScope.launch {
            when (val r = apiCall { notices() }) {
                is Outcome.Ok -> {
                    notices = r.data.items.orEmpty()
                    unreadNotices = 0
                }
                is Outcome.Fail -> noticesError = r.message
            }
            noticesLoading = false
        }
    }

    // ---------- Helpers ----------
    private fun action(name: String, block: suspend () -> Unit) {
        if (busy != null) return
        busy = name
        message = null
        error = null
        viewModelScope.launch {
            try {
                block()
            } finally {
                busy = null
            }
        }
    }

    /** On sign-out: forget everything. */
    fun reset() {
        listJob?.cancel()
        unread = null; unreadNotices = null; inBin = null; message = null; error = null; busy = null
        items = emptyList(); loading = false; refreshing = false; loadingMore = false; listError = null
        page = 0; totalPages = 1
        binItems = emptyList(); binLoading = false; binError = null; binPage = 0; binTotalPages = 1
        binLoaded = false; binStale = false; restoredSomething = false
        notices = emptyList(); noticesLoading = false; noticesError = null
    }

    private companion object {
        const val PER_PAGE = 20
    }
}
