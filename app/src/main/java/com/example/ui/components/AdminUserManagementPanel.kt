package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.MoreTime
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AccountStatus
import com.example.model.AuthTimeUtils
import com.example.model.DEFAULT_USER_DAILY_LIMIT
import com.example.model.TerminalAccount
import com.example.ui.TerminalCopy
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.NotoSansKhmerFamily
import com.example.ui.theme.OnBullionGold
import kotlinx.coroutines.launch

private enum class AdminStatusFilter {
    ALL,
    ACTIVE,
    NOT_ACTIVATED,
    EXPIRED,
    DISABLED
}

@Composable
fun AdminUserManagementPanel(
    copy: TerminalCopy,
    accounts: List<TerminalAccount>,
    todayGmt7Date: String,
    isAdminSyncing: Boolean,
    adminSyncError: String?,
    effectiveBackendUrl: String,
    onSaveBackendUrl: (String) -> String?,
    onRefreshLiveUsers: () -> Unit,
    onClose: () -> Unit,
    onCopyLogin: (username: String, password: String) -> Unit,
    onCopyAllLogins: (formattedBulkText: String) -> Unit,
    onExportCsv: (csvContent: String) -> Unit,
    onCreateUser: (
        newUsername: String,
        newPassword: String,
        dailyLimit: Int,
        expiresAt: String,
        onResult: (Boolean, String) -> Unit
    ) -> Unit,
    onUpdateUser: (
        targetUsername: String,
        newUsername: String?,
        newPassword: String?,
        dailyLimit: Int?,
        active: Boolean?,
        expiresAt: String?,
        resetQuota: Boolean,
        onResult: ((Boolean, String) -> Unit)?
    ) -> Unit,
    onDeleteUser: (targetUsername: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onRenew30Days: (username: String, onResult: ((Boolean, String) -> Unit)?) -> Unit,
    onResetDailyQuota: (username: String, onResult: ((Boolean, String) -> Unit)?) -> Unit,
    onToggleStatus: (username: String, onResult: ((Boolean, String) -> Unit)?) -> Unit,
    embeddedInTab: Boolean = false
) {
    if (!embeddedInTab) {
        BackHandler(onBack = onClose)
    }

    val colors = LocalTerminalColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(AdminStatusFilter.ALL) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showBackendUrlDialog by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<TerminalAccount?>(null) }
    var deletingAccount by remember { mutableStateOf<TerminalAccount?>(null) }

    val nowMs = remember(accounts, todayGmt7Date) { System.currentTimeMillis() }
    val memberAccounts = remember(accounts) { accounts.filter { !it.isAdmin } }

    val activeCount = remember(memberAccounts, nowMs) {
        memberAccounts.count { it.effectiveStatusAt(nowMs) == AccountStatus.ACTIVE && it.firstLoginAt != null }
    }
    val notActivatedCount = remember(memberAccounts, nowMs) {
        memberAccounts.count { it.effectiveStatusAt(nowMs) == AccountStatus.ACTIVE && it.firstLoginAt == null }
    }
    val expiredCount = remember(memberAccounts, nowMs) {
        memberAccounts.count { it.effectiveStatusAt(nowMs) == AccountStatus.EXPIRED }
    }
    val disabledCount = remember(memberAccounts, nowMs) {
        memberAccounts.count { it.effectiveStatusAt(nowMs) == AccountStatus.DISABLED }
    }

    val filteredMembers = remember(memberAccounts, searchQuery, selectedFilter, nowMs) {
        val q = searchQuery.trim().lowercase()
        memberAccounts.filter { acc ->
            val matchesQuery = q.isEmpty() ||
                acc.username.lowercase().contains(q) ||
                acc.password.lowercase().contains(q)
            val status = acc.effectiveStatusAt(nowMs)
            val matchesFilter = when (selectedFilter) {
                AdminStatusFilter.ALL -> true
                AdminStatusFilter.ACTIVE -> status == AccountStatus.ACTIVE && acc.firstLoginAt != null
                AdminStatusFilter.NOT_ACTIVATED -> status == AccountStatus.ACTIVE && acc.firstLoginAt == null
                AdminStatusFilter.EXPIRED -> status == AccountStatus.EXPIRED
                AdminStatusFilter.DISABLED -> status == AccountStatus.DISABLED
            }
            matchesQuery && matchesFilter
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.inputBg,
        unfocusedContainerColor = colors.inputBg,
        focusedBorderColor = colors.gold,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        cursorColor = colors.gold
    )

    val adminContent: @Composable (Modifier) -> Unit = { contentMod ->
        Column(
            modifier = contentMod
                .fillMaxSize()
                .widthIn(max = 880.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Admin Header + Live Backend Sync + Create User CTA
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = colors.card,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = copy.adminPanelTitle,
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = colors.goldText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${copy.adminPanelSubtitle} · $todayGmt7Date GMT+7",
                                fontFamily = NotoSansKhmerFamily,
                                fontSize = 10.5.sp,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isAdminSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = colors.gold
                            )
                        }
                    }

                    // Primary Server Controls: + Create User | Sync Server | Backend /exec URL
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AdminActionChip(
                            label = copy.adminCreateUserBtn,
                            icon = Icons.Rounded.PersonAdd,
                            tint = OnBullionGold,
                            bg = colors.gold,
                            onClick = { showCreateDialog = true },
                            modifier = Modifier
                                .weight(1.15f)
                                .testTag("admin_create_user_button")
                        )
                        AdminActionChip(
                            label = copy.adminSyncUsersBtn,
                            icon = Icons.Rounded.CloudSync,
                            tint = colors.buyText,
                            bg = colors.buyContainer,
                            onClick = onRefreshLiveUsers,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_sync_users_button")
                        )
                        AdminActionChip(
                            label = "/exec URL",
                            icon = Icons.Rounded.CloudDone,
                            tint = colors.goldText,
                            bg = colors.goldContainer,
                            onClick = { showBackendUrlDialog = true },
                            modifier = Modifier
                                .weight(0.85f)
                                .testTag("admin_backend_url_button")
                        )
                    }
                }
            }

            // Server Sync Error Banner (if any)
            if (!adminSyncError.isNullOrBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_sync_error_banner"),
                    color = colors.sellContainer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.sellBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = colors.sellText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = adminSyncError,
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 11.sp,
                            color = colors.sellText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // KPI Summary Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AdminKpiTile("Total", memberAccounts.size.toString(), colors.goldText, Modifier.weight(1f))
                AdminKpiTile(copy.adminFilterActive, activeCount.toString(), colors.buyText, Modifier.weight(1f))
                AdminKpiTile("New", notActivatedCount.toString(), colors.info, Modifier.weight(1f))
                AdminKpiTile(copy.adminFilterExpired, expiredCount.toString(), colors.sellText, Modifier.weight(1f))
                AdminKpiTile(copy.adminFilterDisabled, disabledCount.toString(), colors.standbyText, Modifier.weight(1f))
            }

            // Bulk Admin Actions: Copy All Logins & Download CSV Backup
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminActionChip(
                    label = copy.adminCopyAllBtn,
                    icon = Icons.Rounded.ContentCopy,
                    tint = colors.goldText,
                    bg = colors.goldContainer,
                    onClick = {
                        val bulkText = buildString {
                            appendLine("=== XAUT SIGNAL · MEMBER LOGINS (BY HYAKKI D4R4) ===")
                            memberAccounts.forEach { acc ->
                                appendLine("${acc.username} | ${acc.password} | ${acc.effectiveStatusAt(nowMs).code}")
                            }
                        }
                        onCopyAllLogins(bulkText)
                        scope.launch {
                            snackbarHostState.showSnackbar("Copied ${memberAccounts.size} member logins ✓")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_copy_all_button")
                )
                AdminActionChip(
                    label = copy.adminExportCsvBtn,
                    icon = Icons.Rounded.Download,
                    tint = colors.buyText,
                    bg = colors.buyContainer,
                    onClick = {
                        val csv = buildString {
                            appendLine("Username,Password,Status,UsedToday,DailyLimit,FirstLoginGMT7,ExpiresAtGMT7,DaysLeft")
                            memberAccounts.forEach { acc ->
                                val st = acc.effectiveStatusAt(nowMs).code
                                val used = acc.effectiveUsedToday(todayGmt7Date)
                                val lim = acc.dailyLimit ?: DEFAULT_USER_DAILY_LIMIT
                                val first = acc.firstLoginAt?.let { AuthTimeUtils.formatGmt7DateTime(it) } ?: "Not Activated Yet"
                                val exp = acc.expiresAt?.let { AuthTimeUtils.formatGmt7DateTime(it) } ?: "Not Activated Yet"
                                val days = acc.remainingDaysAt(nowMs)?.toString() ?: "-"
                                appendLine("${acc.username},${acc.password},$st,$used,$lim,\"$first\",\"$exp\",$days")
                            }
                        }
                        onExportCsv(csv)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_export_csv_button")
                )
            }

            // Search Input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.goldText,
                        modifier = Modifier.size(19.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = colors.textMuted,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                },
                placeholder = {
                    Text(
                        text = copy.adminSearchPlaceholder,
                        fontFamily = NotoSansKhmerFamily,
                        fontSize = 12.5.sp,
                        color = colors.textMuted
                    )
                },
                shape = RoundedCornerShape(13.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_search_input")
            )

            // Status Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    AdminStatusFilter.ALL to "${copy.adminFilterAll} (${memberAccounts.size})",
                    AdminStatusFilter.ACTIVE to "${copy.adminFilterActive} ($activeCount)",
                    AdminStatusFilter.NOT_ACTIVATED to "${copy.adminFilterNotActivated} ($notActivatedCount)",
                    AdminStatusFilter.EXPIRED to "${copy.adminFilterExpired} ($expiredCount)",
                    AdminStatusFilter.DISABLED to "${copy.adminFilterDisabled} ($disabledCount)"
                ).forEach { (filter, label) ->
                    val selected = filter == selectedFilter
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) colors.gold else colors.inputBg)
                            .border(
                                width = 1.dp,
                                color = if (selected) colors.gold else colors.border,
                                shape = RoundedCornerShape(9.dp)
                            )
                            .clickable { selectedFilter = filter }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = label,
                            fontFamily = NotoSansKhmerFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (selected) OnBullionGold else colors.textSecondary
                        )
                    }
                }
            }

            // Live Member Directory List
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = filteredMembers,
                    key = { it.username }
                ) { user ->
                    AdminMemberRowCard(
                        copy = copy,
                        user = user,
                        todayGmt7Date = todayGmt7Date,
                        nowMs = nowMs,
                        onCopyLogin = {
                            onCopyLogin(user.username, user.password)
                            scope.launch {
                                snackbarHostState.showSnackbar("Copied ${user.username} credentials ✓")
                            }
                        },
                        onRenew30Days = {
                            onRenew30Days(user.username) { _, msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        },
                        onResetDaily = {
                            onResetDailyQuota(user.username) { _, msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        },
                        onEditUser = { editingAccount = user },
                        onToggleStatus = {
                            onToggleStatus(user.username) { _, msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        },
                        onDeleteUser = { deletingAccount = user }
                    )
                }
            }
        }
    }

    if (embeddedInTab) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .testTag("admin_panel_screen"),
            contentAlignment = Alignment.TopCenter
        ) {
            adminContent(Modifier)
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(12.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = colors.cardElevated,
                    contentColor = colors.textPrimary,
                    actionColor = colors.goldText
                )
            }
        }
    } else {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .testTag("admin_panel_screen"),
            containerColor = colors.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding(),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.border),
                    shadowElevation = 4.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("admin_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = copy.adminCloseBtn,
                                tint = colors.goldText
                            )
                        }
                        Text(
                            text = copy.adminPanelTitle,
                            fontFamily = NotoSansKhmerFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp,
                            color = colors.goldText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = colors.cardElevated,
                        contentColor = colors.textPrimary,
                        actionColor = colors.goldText
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                adminContent(Modifier)
            }
        }
    }

    if (showCreateDialog) {
        CreateUserDialog(
            copy = copy,
            onDismiss = { showCreateDialog = false },
            onConfirm = { newUsername, newPassword, dailyLimit, expiresAt ->
                showCreateDialog = false
                onCreateUser(newUsername, newPassword, dailyLimit, expiresAt) { _, msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            }
        )
    }

    editingAccount?.let { target ->
        EditUserDialog(
            copy = copy,
            account = target,
            onDismiss = { editingAccount = null },
            onSave = { newUsername, newPassword, dailyLimit, active, expiresAt, resetQuota ->
                editingAccount = null
                onUpdateUser(
                    target.username,
                    newUsername,
                    newPassword,
                    dailyLimit,
                    active,
                    expiresAt,
                    resetQuota
                ) { _, msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            }
        )
    }

    deletingAccount?.let { target ->
        DeleteUserConfirmDialog(
            copy = copy,
            account = target,
            onDismiss = { deletingAccount = null },
            onConfirmDelete = {
                deletingAccount = null
                onDeleteUser(target.username) { _, msg ->
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            }
        )
    }

    if (showBackendUrlDialog) {
        BackendUrlConfigDialog(
            copy = copy,
            initialUrl = effectiveBackendUrl,
            onDismiss = { showBackendUrlDialog = false },
            onSave = { url ->
                val err = onSaveBackendUrl(url)
                if (err == null) {
                    showBackendUrlDialog = false
                    scope.launch { snackbarHostState.showSnackbar("Saved global Apps Script backend URL ✓") }
                }
                err
            }
        )
    }
}

@Composable
private fun AdminKpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalTerminalColors.current
    Surface(
        modifier = modifier,
        color = colors.card,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = accent
            )
            Text(
                text = label,
                fontFamily = NotoSansKhmerFamily,
                fontSize = 9.5.sp,
                color = colors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminMemberRowCard(
    copy: TerminalCopy,
    user: TerminalAccount,
    todayGmt7Date: String,
    nowMs: Long,
    onCopyLogin: () -> Unit,
    onRenew30Days: () -> Unit,
    onResetDaily: () -> Unit,
    onEditUser: () -> Unit,
    onToggleStatus: () -> Unit,
    onDeleteUser: () -> Unit
) {
    val colors = LocalTerminalColors.current
    val effectiveStatus = user.effectiveStatusAt(nowMs)
    val usedToday = user.effectiveUsedToday(todayGmt7Date)
    val limit = user.dailyLimit ?: DEFAULT_USER_DAILY_LIMIT
    val daysLeft = user.remainingDaysAt(nowMs)

    val (statusLabel, statusColor, statusBg) = when (effectiveStatus) {
        AccountStatus.ACTIVE -> Triple(copy.adminStatusActive, colors.buyText, colors.buyContainer)
        AccountStatus.EXPIRED -> Triple(copy.adminStatusExpired, colors.sellText, colors.sellContainer)
        AccountStatus.DISABLED -> Triple(copy.adminStatusDisabled, colors.standbyText, colors.standbyContainer)
    }

    val firstLoginText = user.firstLoginAt?.let { AuthTimeUtils.formatGmt7DateTime(it) }
        ?: copy.adminNotActivatedYet

    val expirationText = if (user.expiresAt == null) {
        copy.adminNotActivatedYet
    } else {
        val dateStr = AuthTimeUtils.formatGmt7DateShort(user.expiresAt)
        val daysStr = daysLeft?.let { " (${copy.daysLeftShort(it)})" }.orEmpty()
        "$dateStr$daysStr"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_user_card_${user.username}"),
        color = colors.card,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header: Username + Password + Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = user.username,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (user.password.isNotBlank()) {
                        Surface(
                            color = colors.inputBg,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, colors.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = colors.goldText,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = user.password,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    color = colors.goldText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Surface(
                    color = statusBg,
                    shape = RoundedCornerShape(7.dp),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = statusLabel,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            // Metrics Grid: Daily Usage | First Login | Expiration
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.inputBg)
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(0.75f)) {
                    Text(
                        text = copy.adminColUsage,
                        fontFamily = NotoSansKhmerFamily,
                        fontSize = 9.sp,
                        color = colors.textMuted
                    )
                    Text(
                        text = "$usedToday / $limit",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = if (usedToday >= limit) colors.sellText else colors.textPrimary
                    )
                }
                Column(modifier = Modifier.weight(1.1f)) {
                    Text(
                        text = copy.adminColFirstLogin,
                        fontFamily = NotoSansKhmerFamily,
                        fontSize = 9.sp,
                        color = colors.textMuted
                    )
                    Text(
                        text = firstLoginText,
                        fontFamily = NotoSansKhmerFamily,
                        fontSize = 10.5.sp,
                        color = if (user.firstLoginAt == null) colors.textMuted else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(modifier = Modifier.weight(1.25f)) {
                    Text(
                        text = copy.adminColExpires,
                        fontFamily = NotoSansKhmerFamily,
                        fontSize = 9.sp,
                        color = colors.textMuted
                    )
                    Text(
                        text = expirationText,
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.5.sp,
                        color = when {
                            user.expiresAt == null -> colors.textMuted
                            effectiveStatus == AccountStatus.EXPIRED -> colors.sellText
                            else -> colors.buyText
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = colors.borderSubtle)

            // Row 1: Copy Login | +30 Days | Reset Quota
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AdminActionChip(
                    label = copy.adminCopyLoginBtn,
                    icon = Icons.Rounded.ContentCopy,
                    tint = colors.goldText,
                    bg = colors.goldContainer,
                    onClick = onCopyLogin,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_copy_${user.username}")
                )
                AdminActionChip(
                    label = copy.adminRenew30dBtn,
                    icon = Icons.Rounded.MoreTime,
                    tint = colors.buyText,
                    bg = colors.buyContainer,
                    onClick = onRenew30Days,
                    modifier = Modifier
                        .weight(1.15f)
                        .testTag("admin_renew_${user.username}")
                )
                AdminActionChip(
                    label = copy.adminResetDailyBtn,
                    icon = Icons.Rounded.Refresh,
                    tint = colors.info,
                    bg = colors.info.copy(alpha = if (colors.isDark) 0.16f else 0.10f),
                    onClick = onResetDaily,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_reset_quota_${user.username}")
                )
            }

            // Row 2: Edit User | Disable / Enable | Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AdminActionChip(
                    label = copy.adminEditUserBtn,
                    icon = Icons.Rounded.Edit,
                    tint = colors.textPrimary,
                    bg = colors.inputBg,
                    onClick = onEditUser,
                    modifier = Modifier
                        .weight(1.1f)
                        .testTag("admin_edit_user_${user.username}")
                )
                val isDisabled = user.status == AccountStatus.DISABLED
                AdminActionChip(
                    label = if (isDisabled) copy.adminEnableBtn else copy.adminDisableBtn,
                    icon = if (isDisabled) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                    tint = if (isDisabled) colors.buyText else colors.standbyText,
                    bg = if (isDisabled) colors.buyContainer else colors.standbyContainer,
                    onClick = onToggleStatus,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("admin_toggle_status_${user.username}")
                )
                AdminActionChip(
                    label = copy.adminDeleteUserBtn,
                    icon = Icons.Rounded.DeleteOutline,
                    tint = colors.sellText,
                    bg = colors.sellContainer,
                    onClick = onDeleteUser,
                    modifier = Modifier
                        .weight(0.85f)
                        .testTag("admin_delete_${user.username}")
                )
            }
        }
    }
}

@Composable
private fun AdminActionChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick),
        color = bg,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(13.5.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontFamily = NotoSansKhmerFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
