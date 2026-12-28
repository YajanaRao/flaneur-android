package com.yajanarao.flaneur.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yajanarao.flaneur.core.CalcResult
import com.yajanarao.flaneur.core.Calculator
import com.yajanarao.flaneur.core.FieldRole
import com.yajanarao.flaneur.core.FlaneurTheme
import com.yajanarao.flaneur.core.GhostCompletion
import com.yajanarao.flaneur.core.GhostText
import com.yajanarao.flaneur.core.Mark
import com.yajanarao.flaneur.core.Match
import com.yajanarao.flaneur.core.SearchField
import com.yajanarao.flaneur.core.UrlIntent
import com.yajanarao.flaneur.data.AppRepository
import com.yajanarao.flaneur.data.AppShortcut
import com.yajanarao.flaneur.data.ContactEntry
import com.yajanarao.flaneur.data.ContactsRepository
import com.yajanarao.flaneur.data.InstalledApp
import com.yajanarao.flaneur.data.LiveNotification
import com.yajanarao.flaneur.data.NotificationStore
import com.yajanarao.flaneur.data.PermissionStatus
import com.yajanarao.flaneur.data.PinnedQuickShortcut
import com.yajanarao.flaneur.data.PrefsStore
import com.yajanarao.flaneur.data.RecentAppEntry
import com.yajanarao.flaneur.data.RecentUrlEntry
import com.yajanarao.flaneur.data.SystemActions
import com.yajanarao.flaneur.data.UsageRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QuickSlotTarget(
    val label: String,
    val glyph: String,
    val app: InstalledApp?,
    val shortcut: AppShortcut?,
    val isCustomPinned: Boolean,
)

sealed interface SearchHit {
    val stableKey: String

    data class Calc(val result: CalcResult) : SearchHit {
        override val stableKey: String = "calc:${result.expression}"
    }

    data class DndToggle(val isDndActive: Boolean, val titleMarks: List<Mark>) : SearchHit {
        override val stableKey: String = "sys:dnd"
    }

    data class OpenSettings(val titleMarks: List<Mark>) : SearchHit {
        override val stableKey: String = "sys:settings"
    }

    data class AppTree(val app: InstalledApp, val titleMarks: List<Mark>) : SearchHit {
        override val stableKey: String = "tree:${app.componentName.flattenToShortString()}"
    }

    data class Person(
        val contact: ContactEntry,
        val titleMarks: List<Mark>,
        val subtitleMarks: List<Mark>,
    ) : SearchHit {
        override val stableKey: String = "person:${contact.id}"
    }

    data class Shortcut(
        val app: InstalledApp,
        val shortcut: AppShortcut,
        val titleMarks: List<Mark>,
    ) : SearchHit {
        override val stableKey: String = "sc:${app.packageName}/${shortcut.id}"
    }

    data class RecentApp(val app: InstalledApp, val ageLabel: String) : SearchHit {
        override val stableKey: String = "recent:${app.componentName.flattenToShortString()}"
    }

    data class App(val app: InstalledApp, val titleMarks: List<Mark>) : SearchHit {
        override val stableKey: String = "app:${app.componentName.flattenToShortString()}"
    }

    data class SavedUrl(
        val entry: RecentUrlEntry,
        val displayUrl: String,
        val titleMarks: List<Mark>,
        val subtitleMarks: List<Mark>,
    ) : SearchHit {
        override val stableKey: String = "url:${entry.url}"
    }

    data class DirectUrl(val url: String) : SearchHit {
        override val stableKey: String = "direct:$url"
    }

    data class WebSearch(val query: String) : SearchHit {
        override val stableKey: String = "web:$query"
    }
}

data class LauncherUiState(
    val theme: FlaneurTheme = FlaneurTheme.OBSIDIAN,
    val installedApps: List<InstalledApp> = emptyList(),
    val pinnedApps: List<InstalledApp> = emptyList(),
    val pinnedPackageSet: Set<String> = emptySet(),
    val expandedAnchorPackage: String? = null,
    val otpNotification: LiveNotification? = null,
    val unreadNotifications: List<LiveNotification> = emptyList(),
    val mutedNotificationCount: Int = 0,
    val isDndActive: Boolean = false,
    val quickSlot: QuickSlotTarget = QuickSlotTarget("Shortcut", "⊞", null, null, false),
    val availableLetters: List<String> = emptyList(),
    val activeScrubLetter: String? = null,
    val searchOpen: Boolean = false,
    val searchQuery: String = "",
    val searchHits: List<SearchHit> = emptyList(),
    val ghostCompletion: GhostCompletion? = null,
    val actionSheetApp: InstalledApp? = null,
    val settingsSheetOpen: Boolean = false,
    val permissionStatus: PermissionStatus = PermissionStatus(),
    val toastMessage: String? = null,
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefsStore = PrefsStore(appContext)
    private val appRepository = AppRepository(appContext, viewModelScope)
    private val usageRepository = UsageRepository(appContext)
    private val contactsRepository = ContactsRepository(appContext)

    private val _uiState = MutableStateFlow(
        LauncherUiState(
            theme = prefsStore.getTheme(),
            isDndActive = SystemActions.isDndActive(appContext),
            permissionStatus = SystemActions.getPermissionStatus(appContext),
        )
    )
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    private var pinnedPackageOrder: List<String> = emptyList()
    private var pinnedQuickShortcut: PinnedQuickShortcut? = prefsStore.getPinnedQuickShortcut()
    private var recentUrls: List<RecentUrlEntry> = prefsStore.getRecentUrls()
    private var usageRecents: List<RecentAppEntry> = emptyList()
    private val sessionRecents = LinkedHashMap<String, Long>()
    private var contacts: List<ContactEntry> = emptyList()
    private var allNotifications: List<LiveNotification> = emptyList()
    private var toastJob: Job? = null

    init {
        viewModelScope.launch {
            appRepository.apps.collect { apps ->
                onInstalledAppsChanged(apps)
            }
        }
        viewModelScope.launch {
            NotificationStore.notifications.collect { notifications ->
                allNotifications = notifications
                recomputeLiveNotifications()
            }
        }
        refreshAll()
    }

    override fun onCleared() {
        appRepository.unregister()
        super.onCleared()
    }

    fun onResume() {
        val permissions = SystemActions.getPermissionStatus(appContext)
        val dndActive = SystemActions.isDndActive(appContext)
        _uiState.update {
            it.copy(
                permissionStatus = permissions,
                isDndActive = dndActive,
            )
        }
        recomputeLiveNotifications()
        refreshAll()
    }

    fun onHomePressed() {
        _uiState.update {
            it.copy(
                searchOpen = false,
                searchQuery = "",
                ghostCompletion = null,
                activeScrubLetter = null,
                actionSheetApp = null,
                settingsSheetOpen = false,
                expandedAnchorPackage = null,
            )
        }
    }

    private fun refreshAll() {
        viewModelScope.launch {
            appRepository.refresh()
            refreshRecentsAndContacts()
        }
    }

    private suspend fun refreshRecentsAndContacts() {
        usageRecents = usageRepository.loadRecentApps(
            excludedPackages = pinnedPackageOrder.toSet(),
            limit = 12,
        )
        contacts = contactsRepository.loadContacts()
        if (_uiState.value.searchOpen) {
            recomputeSearch()
        }
    }

    private fun onInstalledAppsChanged(apps: List<InstalledApp>) {
        pinnedPackageOrder = prefsStore.getOrInitPinnedPackages(apps)
        val appByPkg = LinkedHashMap<String, InstalledApp>(apps.size)
        for (app in apps) {
            appByPkg.putIfAbsent(app.packageName, app)
        }
        val pinnedApps = pinnedPackageOrder.mapNotNull { appByPkg[it] }
        val letters = apps.map { it.firstLetter }.distinct().sortedWith(
            compareBy<String> { it == "#" }.thenBy { it }
        )
        val quickSlot = resolveQuickSlot(apps)

        _uiState.update { state ->
            val keepExpanded = state.expandedAnchorPackage?.takeIf { pkg ->
                pinnedApps.any { it.packageName == pkg }
            }
            state.copy(
                installedApps = apps,
                pinnedApps = pinnedApps,
                pinnedPackageSet = pinnedPackageOrder.toSet(),
                expandedAnchorPackage = keepExpanded,
                availableLetters = letters,
                quickSlot = quickSlot,
            )
        }

        if (_uiState.value.searchOpen) {
            recomputeSearch()
        }
    }

    private fun recomputeLiveNotifications() {
        val dnd = _uiState.value.isDndActive
        val otp = allNotifications.firstOrNull { it.otpMatch != null }
        val unreads = allNotifications.filter { it.otpMatch == null }.take(3)
        _uiState.update {
            it.copy(
                otpNotification = if (dnd) null else otp,
                unreadNotifications = if (dnd) emptyList() else unreads,
                mutedNotificationCount = allNotifications.size,
            )
        }
    }

    private fun resolveQuickSlot(apps: List<InstalledApp>): QuickSlotTarget {
        val saved = pinnedQuickShortcut
        if (saved != null) {
            val owner = apps.firstOrNull { it.packageName == saved.packageName }
            val shortcut = owner?.shortcuts?.firstOrNull { it.id == saved.shortcutId }
            if (owner != null && shortcut != null) {
                return QuickSlotTarget(
                    label = saved.label.ifBlank { shortcut.displayLabel }.take(14),
                    glyph = "⊞",
                    app = owner,
                    shortcut = shortcut,
                    isCustomPinned = true,
                )
            }
        }

        // Auto-detect CRED Scan/Pay QR shortcut if CRED is installed
        val credApp = apps.firstOrNull {
            it.packageName == "com.dreamplug.androidapp" || it.label.equals("CRED", ignoreCase = true)
        }
        if (credApp != null) {
            val scanShortcut = credApp.shortcuts.firstOrNull { sc ->
                val text = "${sc.shortLabel} ${sc.longLabel} ${sc.id}".lowercase()
                text.contains("scan") || text.contains("qr") || text.contains("pay")
            } ?: credApp.shortcuts.firstOrNull()
            return QuickSlotTarget(
                label = if (scanShortcut != null) "CRED Scan" else "CRED",
                glyph = "⊞",
                app = credApp,
                shortcut = scanShortcut,
                isCustomPinned = false,
            )
        }

        // Smart fallback: GPay scan shortcut/app if installed
        val gpayApp = apps.firstOrNull {
            it.packageName == "com.google.android.apps.nbu.paisa.user" ||
                it.label.equals("GPay", ignoreCase = true) ||
                it.label.equals("Google Pay", ignoreCase = true)
        }
        if (gpayApp != null) {
            val scanShortcut = gpayApp.shortcuts.firstOrNull { sc ->
                val text = "${sc.shortLabel} ${sc.longLabel} ${sc.id}".lowercase()
                text.contains("scan") || text.contains("qr")
            } ?: gpayApp.shortcuts.firstOrNull()
            return QuickSlotTarget(
                label = if (scanShortcut != null) "Scan QR" else "GPay",
                glyph = "⊞",
                app = gpayApp,
                shortcut = scanShortcut,
                isCustomPinned = false,
            )
        }

        return QuickSlotTarget(
            label = "Shortcut",
            glyph = "⊞",
            app = null,
            shortcut = null,
            isCustomPinned = false,
        )
    }

    // === Home Actions ===

    fun setTheme(theme: FlaneurTheme) {
        prefsStore.setTheme(theme)
        _uiState.update { it.copy(theme = theme) }
        showToast("${theme.displayName} theme")
    }

    fun toggleAnchorExpanded(packageName: String) {
        _uiState.update { state ->
            state.copy(
                expandedAnchorPackage = if (state.expandedAnchorPackage == packageName) null else packageName,
            )
        }
    }

    fun launchApp(app: InstalledApp) {
        recordLocalLaunch(app.packageName)
        if (!appRepository.launchApp(app)) {
            showToast("Couldn't open ${app.label}")
        }
    }

    fun launchShortcut(app: InstalledApp, shortcut: AppShortcut) {
        recordLocalLaunch(app.packageName)
        if (!appRepository.launchShortcut(shortcut)) {
            showToast("Couldn't launch ${shortcut.displayLabel}")
        }
    }

    fun pinShortcutToQuickSlot(app: InstalledApp, shortcut: AppShortcut) {
        val label = shortcut.displayLabel.take(14)
        val pinned = PinnedQuickShortcut(
            packageName = app.packageName,
            shortcutId = shortcut.id,
            label = label,
        )
        pinnedQuickShortcut = pinned
        prefsStore.setPinnedQuickShortcut(pinned)
        val resolved = resolveQuickSlot(_uiState.value.installedApps)
        _uiState.update { it.copy(quickSlot = resolved) }
        showToast("Pinned \"$label\" to Quick Strip")
    }

    fun clearPinnedQuickSlot() {
        pinnedQuickShortcut = null
        prefsStore.setPinnedQuickShortcut(null)
        val resolved = resolveQuickSlot(_uiState.value.installedApps)
        _uiState.update { it.copy(quickSlot = resolved) }
        showToast("Quick Strip reset to auto")
    }

    fun onQuickSlotTap() {
        val slot = _uiState.value.quickSlot
        when {
            slot.shortcut != null && slot.app != null -> launchShortcut(slot.app, slot.shortcut)
            slot.app != null -> launchApp(slot.app)
            else -> {
                _uiState.update { it.copy(settingsSheetOpen = true) }
                showToast("Pick a shortcut to pin here")
            }
        }
    }

    fun onDndToggle() {
        val newState = SystemActions.toggleDnd(appContext)
        if (newState == null) {
            showToast("Grant Do Not Disturb access in Settings")
            return
        }
        _uiState.update {
            it.copy(
                isDndActive = newState,
                permissionStatus = SystemActions.getPermissionStatus(appContext),
            )
        }
        recomputeLiveNotifications()
        showToast(if (newState) "Do Not Disturb ON" else "Do Not Disturb OFF")
    }

    fun onCameraTap() {
        if (!SystemActions.launchCamera(appContext)) {
            val camApp = _uiState.value.installedApps.firstOrNull {
                it.label.equals("Camera", ignoreCase = true) ||
                    it.packageName.contains("camera", ignoreCase = true)
            }
            if (camApp != null) {
                launchApp(camApp)
            } else {
                showToast("No camera app found")
            }
        }
    }

    fun onOtpTap(notification: LiveNotification) {
        val otp = notification.otpMatch ?: return
        SystemActions.copyToClipboard(appContext, "OTP", otp.code)
        NotificationStore.dismiss(notification.key)
        showToast("Copied OTP ${otp.code}")
    }

    fun onNotificationTap(notification: LiveNotification) {
        val intent = notification.contentIntent
        if (intent != null) {
            val sent = runCatching { intent.send(); true }.getOrDefault(false)
            if (sent) return
        }
        val app = _uiState.value.installedApps.firstOrNull { it.packageName == notification.packageName }
        if (app != null) {
            launchApp(app)
        } else {
            showToast("Opened ${notification.appLabel}")
        }
    }

    // === A-Z Rail ===

    fun setScrubLetter(letter: String?) {
        _uiState.update { it.copy(activeScrubLetter = letter) }
    }

    fun appsForLetter(letter: String): List<InstalledApp> =
        _uiState.value.installedApps.filter { it.firstLetter == letter }

    // === Action & Settings Sheets ===

    fun openActionSheet(app: InstalledApp) {
        _uiState.update { it.copy(actionSheetApp = app) }
    }

    fun closeActionSheet() {
        _uiState.update { it.copy(actionSheetApp = null) }
    }

    fun togglePinApp(app: InstalledApp) {
        val current = pinnedPackageOrder.toMutableList()
        val pinned: Boolean
        if (app.packageName in current) {
            current.remove(app.packageName)
            pinned = false
        } else {
            current.add(app.packageName)
            pinned = true
        }
        pinnedPackageOrder = current
        prefsStore.setPinnedPackages(current)
        onInstalledAppsChanged(_uiState.value.installedApps)
        closeActionSheet()
        showToast(if (pinned) "Pinned ${app.label}" else "Unpinned ${app.label}")
    }

    fun openAppInfo(app: InstalledApp) {
        closeActionSheet()
        SystemActions.openAppInfo(appContext, app.packageName)
    }

    fun uninstallApp(app: InstalledApp) {
        closeActionSheet()
        SystemActions.uninstallApp(appContext, app.packageName)
    }

    fun openSettingsSheet() {
        _uiState.update {
            it.copy(
                settingsSheetOpen = true,
                permissionStatus = SystemActions.getPermissionStatus(appContext),
            )
        }
    }

    fun closeSettingsSheet() {
        _uiState.update { it.copy(settingsSheetOpen = false) }
    }

    fun openDefaultHomeSettings() = SystemActions.openDefaultHomeSettings(appContext)
    fun openNotificationSettings() = SystemActions.openNotificationListenerSettings(appContext)
    fun openDndSettings() = SystemActions.openDndSettings(appContext)
    fun openUsageSettings() = SystemActions.openUsageAccessSettings(appContext)

    fun onContactsPermissionResult(granted: Boolean) {
        _uiState.update {
            it.copy(permissionStatus = SystemActions.getPermissionStatus(appContext))
        }
        if (granted) {
            showToast("Contacts enabled for search")
            viewModelScope.launch { refreshRecentsAndContacts() }
        }
    }

    // === Bottom-Up Search ===

    fun openSearch(prefill: String = "") {
        _uiState.update {
            it.copy(
                searchOpen = true,
                searchQuery = prefill,
                activeScrubLetter = null,
                actionSheetApp = null,
                settingsSheetOpen = false,
            )
        }
        recomputeSearch()
        viewModelScope.launch { refreshRecentsAndContacts() }
    }

    fun closeSearch() {
        _uiState.update {
            it.copy(
                searchOpen = false,
                searchQuery = "",
                ghostCompletion = null,
            )
        }
    }

    fun updateSearchQuery(newQuery: String) {
        _uiState.update { it.copy(searchQuery = newQuery) }
        recomputeSearch()
    }

    fun acceptGhostCompletion(): String {
        val ghost = _uiState.value.ghostCompletion ?: return _uiState.value.searchQuery
        updateSearchQuery(ghost.full)
        return ghost.full
    }

    fun executeTopHit() {
        val top = _uiState.value.searchHits.firstOrNull() ?: return
        executeHit(top)
    }

    fun executeHit(hit: SearchHit) {
        when (hit) {
            is SearchHit.Calc -> {
                SystemActions.copyToClipboard(appContext, "Calculation", hit.result.formatted)
                closeSearch()
                showToast("Copied ${hit.result.formatted}")
            }
            is SearchHit.DndToggle -> {
                closeSearch()
                onDndToggle()
            }
            is SearchHit.OpenSettings -> {
                closeSearch()
                openSettingsSheet()
            }
            is SearchHit.AppTree -> {
                closeSearch()
                launchApp(hit.app)
            }
            is SearchHit.Person -> {
                closeSearch()
                openWhatsApp(hit.contact)
            }
            is SearchHit.Shortcut -> {
                closeSearch()
                launchShortcut(hit.app, hit.shortcut)
            }
            is SearchHit.RecentApp -> {
                closeSearch()
                launchApp(hit.app)
            }
            is SearchHit.App -> {
                closeSearch()
                launchApp(hit.app)
            }
            is SearchHit.SavedUrl -> {
                prefsStore.recordRecentUrl(hit.entry.url, hit.entry.title)
                recentUrls = prefsStore.getRecentUrls()
                closeSearch()
                SystemActions.openUrl(appContext, hit.entry.url)
            }
            is SearchHit.DirectUrl -> {
                prefsStore.recordRecentUrl(hit.url)
                recentUrls = prefsStore.getRecentUrls()
                closeSearch()
                SystemActions.openUrl(appContext, hit.url)
            }
            is SearchHit.WebSearch -> {
                closeSearch()
                SystemActions.openWebSearch(appContext, hit.query)
            }
        }
    }

    fun openWhatsApp(contact: ContactEntry) {
        if (!SystemActions.openWhatsApp(appContext, contact.digitsOnly)) {
            showToast("Couldn't open WhatsApp for ${contact.name}")
        }
    }

    fun dialContact(contact: ContactEntry) {
        if (!SystemActions.dialPhone(appContext, contact.phone)) {
            showToast("Couldn't dial ${contact.name}")
        }
    }

    private fun recomputeSearch() {
        val state = _uiState.value
        val query = state.searchQuery
        val trimmed = query.trim()

        if (trimmed.isEmpty()) {
            val recentHits = buildEmptyQueryRecents(state.installedApps, state.pinnedPackageSet)
            _uiState.update { it.copy(searchHits = recentHits, ghostCompletion = null) }
            return
        }

        val hits = ArrayList<SearchHit>()

        // 1. Inline Calculator
        Calculator.evaluate(trimmed)?.let { calc ->
            hits.add(SearchHit.Calc(calc))
        }

        // 2. System actions: DND toggle & Settings/Theme
        val dndText = if (state.isDndActive) "Turn Off Do Not Disturb" else "Enable Do Not Disturb"
        val lower = trimmed.lowercase()
        if (lower.length >= 2 && ("dnd".startsWith(lower) || "do not disturb".contains(lower) || "mute".startsWith(lower))) {
            val marks = Match.scoreText(trimmed, dndText)?.second ?: emptyList()
            hits.add(SearchHit.DndToggle(isDndActive = state.isDndActive, titleMarks = marks))
        }
        if (lower.length >= 3 && ("theme".startsWith(lower) || "flaneur settings".contains(lower) || "permissions".startsWith(lower))) {
            val label = "Flaneur Settings & Themes"
            val marks = Match.scoreText(trimmed, label)?.second ?: emptyList()
            hits.add(SearchHit.OpenSettings(titleMarks = marks))
        }

        // 3. Match installed apps via deterministic Match engine
        val appRankings = Match.rank(
            query = trimmed,
            items = state.installedApps,
            fieldsOf = { app ->
                listOf(
                    SearchField(FieldRole.TITLE, app.label),
                    SearchField(FieldRole.EXTRA, app.packageName),
                )
            },
            behavior = { app -> if (app.packageName in state.pinnedPackageSet) 0.4 else 0.0 },
            limit = 10,
        )

        // Dominant app tree: if top app has shortcuts and matches cleanly on prefix/strong title
        val topAppRanking = appRankings.firstOrNull()
        val dominantApp = if (
            trimmed.length >= 2 &&
            topAppRanking != null &&
            topAppRanking.item.shortcuts.isNotEmpty() &&
            (topAppRanking.item.label.startsWith(trimmed, ignoreCase = true) ||
                topAppRanking.titleMarks.firstOrNull()?.start == 0)
        ) {
            topAppRanking
        } else {
            null
        }

        if (dominantApp != null) {
            hits.add(SearchHit.AppTree(dominantApp.item, dominantApp.titleMarks))
        }

        // 4. Contacts (when READ_CONTACTS granted)
        if (contacts.isNotEmpty()) {
            val contactRankings = Match.rank(
                query = trimmed,
                items = contacts,
                fieldsOf = { c ->
                    listOf(
                        SearchField(FieldRole.TITLE, c.name),
                        SearchField(FieldRole.SUBTITLE, c.phone),
                    )
                },
                limit = 4,
            )
            for (r in contactRankings) {
                hits.add(SearchHit.Person(r.item, r.titleMarks, r.subtitleMarks))
            }
        }

        // 5. Direct App Shortcuts across all non-dominant apps
        data class AppAndShortcut(val app: InstalledApp, val shortcut: AppShortcut)
        val allShortcuts = state.installedApps.flatMap { app ->
            if (dominantApp != null && app.packageName == dominantApp.item.packageName) {
                emptyList()
            } else {
                app.shortcuts.map { AppAndShortcut(app, it) }
            }
        }
        if (allShortcuts.isNotEmpty()) {
            val shortcutRankings = Match.rank(
                query = trimmed,
                items = allShortcuts,
                fieldsOf = { pair ->
                    listOf(
                        SearchField(FieldRole.TITLE, pair.shortcut.displayLabel),
                        SearchField(FieldRole.SUBTITLE, pair.app.label),
                    )
                },
                limit = 4,
            )
            for (r in shortcutRankings) {
                hits.add(SearchHit.Shortcut(r.item.app, r.item.shortcut, r.titleMarks))
            }
        }

        // 6. Saved / Recent URLs (eligible for GhostText when #1)
        val urlRankings = if (trimmed.length >= 2) {
            Match.rank(
                query = trimmed,
                items = recentUrls,
                fieldsOf = { entry ->
                    val display = stripScheme(entry.url)
                    listOf(
                        SearchField(FieldRole.TITLE, display),
                        SearchField(FieldRole.SUBTITLE, entry.title),
                    )
                },
                limit = 3,
            )
        } else {
            emptyList()
        }

        // If a saved URL is a strict URL prefix match and no dominant app/calc took #1, place it ahead of remaining apps
        val prefixUrlHits = ArrayList<SearchHit.SavedUrl>()
        val otherUrlHits = ArrayList<SearchHit.SavedUrl>()
        for (r in urlRankings) {
            val hit = SearchHit.SavedUrl(
                entry = r.item,
                displayUrl = stripScheme(r.item.url),
                titleMarks = r.titleMarks,
                subtitleMarks = r.subtitleMarks,
            )
            if (GhostText.matchesUrlPrefix(trimmed, r.item.url)) {
                prefixUrlHits.add(hit)
            } else {
                otherUrlHits.add(hit)
            }
        }

        // Remaining matching apps (excluding dominant app already shown with trunk)
        val remainingApps = appRankings
            .filterNot { dominantApp != null && it.item.componentName == dominantApp.item.componentName }
            .take(6)

        val directUrl = UrlIntent.parse(trimmed)

        // If the query itself is an exact URL intent (e.g. localhost:3000, github.com) and no prefix SavedUrl matched, surface it high
        if (prefixUrlHits.isNotEmpty() && hits.isEmpty() && remainingApps.none { it.item.label.startsWith(trimmed, ignoreCase = true) }) {
            hits.addAll(prefixUrlHits)
            remainingApps.forEach { hits.add(SearchHit.App(it.item, it.titleMarks)) }
        } else {
            remainingApps.forEach { hits.add(SearchHit.App(it.item, it.titleMarks)) }
            hits.addAll(prefixUrlHits)
        }
        hits.addAll(otherUrlHits)

        if (directUrl != null && prefixUrlHits.none { it.entry.url.equals(directUrl, ignoreCase = true) }) {
            // Put direct URL ahead of fallback; if nothing else matched, it becomes #1
            hits.add(SearchHit.DirectUrl(directUrl))
        }

        // Always keep Web Search as fallback when query isn't pure math
        if (hits.none { it is SearchHit.Calc }) {
            hits.add(SearchHit.WebSearch(trimmed))
        }

        // Ghost text strictly mirrors #1 when #1 is a SavedUrl
        val topHit = hits.firstOrNull()
        val ghost = if (topHit is SearchHit.SavedUrl) {
            GhostText.completion(query, topHit.entry.url)
        } else {
            null
        }

        _uiState.update {
            it.copy(
                searchHits = hits,
                ghostCompletion = ghost,
            )
        }
    }

    private fun buildEmptyQueryRecents(
        apps: List<InstalledApp>,
        pinnedPackages: Set<String>,
    ): List<SearchHit> {
        val now = System.currentTimeMillis()
        val appByPkg = LinkedHashMap<String, InstalledApp>(apps.size)
        for (app in apps) {
            appByPkg.putIfAbsent(app.packageName, app)
        }

        // Merge in-session launches with UsageStatsManager data
        val merged = HashMap<String, Long>()
        for (entry in usageRecents) {
            if (entry.packageName !in pinnedPackages) {
                merged[entry.packageName] = entry.lastUsedMillis
            }
        }
        for ((pkg, ts) in sessionRecents) {
            if (pkg !in pinnedPackages) {
                val prev = merged[pkg]
                if (prev == null || ts > prev) merged[pkg] = ts
            }
        }

        val recentHits = merged.entries
            .sortedByDescending { it.value }
            .mapNotNull { (pkg, ts) ->
                val app = appByPkg[pkg] ?: return@mapNotNull null
                SearchHit.RecentApp(app = app, ageLabel = formatRelativeAge(ts, now))
            }
            .take(5)
            .toMutableList()

        // Graceful fallback when Usage Access isn't granted yet: fill with top non-pinned apps
        if (recentHits.size < 5) {
            val usedPkgs = recentHits.map { it.app.packageName }.toSet()
            for (app in apps) {
                if (recentHits.size >= 5) break
                if (app.packageName in pinnedPackages || app.packageName in usedPkgs) continue
                recentHits.add(SearchHit.RecentApp(app = app, ageLabel = ""))
            }
        }

        return recentHits
    }

    private fun recordLocalLaunch(packageName: String) {
        sessionRecents[packageName] = System.currentTimeMillis()
    }

    private fun stripScheme(url: String): String =
        url.removePrefix("https://").removePrefix("http://").removeSuffix("/")

    fun showToast(message: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = message) }
        toastJob = viewModelScope.launch {
            delay(1900L)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    companion object {
        fun formatRelativeAge(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
            val deltaSec = ((nowMillis - timestampMillis) / 1000L).coerceAtLeast(0L)
            return when {
                deltaSec < 60L -> "now"
                deltaSec < 3600L -> "${deltaSec / 60L}m"
                deltaSec < 86_400L -> "${deltaSec / 3600L}h"
                else -> "${deltaSec / 86_400L}d"
            }
        }
    }
}
