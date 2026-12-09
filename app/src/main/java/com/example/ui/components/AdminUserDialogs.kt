package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppsScriptBackendClient
import com.example.model.AccountStatus
import com.example.model.DEFAULT_USER_DAILY_LIMIT
import com.example.model.THIRTY_DAYS_MS
import com.example.model.TerminalAccount
import com.example.ui.TerminalCopy
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.NotoSansKhmerFamily
import com.example.ui.theme.OnBullionGold

@Composable
fun CreateUserDialog(
    copy: TerminalCopy,
    onDismiss: () -> Unit,
    onConfirm: (username: String, password: String, dailyLimit: Int, expiresAt: String) -> Unit
) {
    val colors = LocalTerminalColors.current
    val defaultExpiry = remember {
        AppsScriptBackendClient.formatExpiresAtIsoDate(System.currentTimeMillis() + THIRTY_DAYS_MS)
    }

    var newUsername by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var dailyLimitInput by remember { mutableStateOf(DEFAULT_USER_DAILY_LIMIT.toString()) }
    var expiresAtInput by remember { mutableStateOf(defaultExpiry) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.inputBg,
        unfocusedContainerColor = colors.inputBg,
        focusedBorderColor = colors.gold,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        title = {
            Text(
                text = copy.adminCreateUserTitle,
                fontFamily = NotoSansKhmerFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.5.sp,
                color = colors.goldText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = newUsername,
                    onValueChange = {
                        newUsername = it
                        validationError = null
                    },
                    singleLine = true,
                    label = { Text("Username", fontFamily = NotoSansKhmerFamily, fontSize = 11.sp) },
                    placeholder = { Text("e.g. user101", fontFamily = JetBrainsMonoFamily, fontSize = 12.sp) },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_create_username_input")
                )

                OutlinedTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        validationError = null
                    },
                    singleLine = true,
                    label = { Text("Password", fontFamily = NotoSansKhmerFamily, fontSize = 11.sp) },
                    placeholder = { Text("Min 4 characters", fontFamily = NotoSansKhmerFamily, fontSize = 12.sp) },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_create_password_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = dailyLimitInput,
                        onValueChange = {
                            dailyLimitInput = it.filter { ch -> ch.isDigit() }
                            validationError = null
                        },
                        singleLine = true,
                        label = { Text("Daily Limit", fontFamily = NotoSansKhmerFamily, fontSize = 11.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(0.85f)
                            .testTag("admin_create_limit_input")
                    )
                    OutlinedTextField(
                        value = expiresAtInput,
                        onValueChange = {
                            expiresAtInput = it
                            validationError = null
                        },
                        singleLine = true,
                        label = { Text("Expires (YYYY-MM-DD)", fontFamily = NotoSansKhmerFamily, fontSize = 10.sp) },
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1.15f)
                            .testTag("admin_create_expiry_input")
                    )
                }

                validationError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.sellText
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val u = newUsername.trim()
                    val p = newPassword.trim()
                    val lim = dailyLimitInput.trim().toIntOrNull() ?: DEFAULT_USER_DAILY_LIMIT
                    when {
                        u.length < 3 -> validationError = "Username must be at least 3 characters."
                        p.length < 4 -> validationError = "Password must be at least 4 characters."
                        lim <= 0 -> validationError = "Daily limit must be at least 1."
                        else -> onConfirm(u, p, lim, expiresAtInput.trim())
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.gold,
                    contentColor = OnBullionGold
                ),
                modifier = Modifier.testTag("admin_create_confirm_button")
            ) {
                Text(
                    text = copy.adminCreateUserBtn,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = copy.cancel,
                    fontFamily = NotoSansKhmerFamily,
                    color = colors.textSecondary
                )
            }
        }
    )
}

@Composable
fun EditUserDialog(
    copy: TerminalCopy,
    account: TerminalAccount,
    onDismiss: () -> Unit,
    onSave: (
        newUsername: String?,
        newPassword: String?,
        dailyLimit: Int,
        active: Boolean,
        expiresAt: String,
        resetQuota: Boolean
    ) -> Unit
) {
    val colors = LocalTerminalColors.current
    var editedUsername by remember(account.username) { mutableStateOf(account.username) }
    var editedPassword by remember(account.username) { mutableStateOf(account.password) }
    var dailyLimitInput by remember(account.username) {
        mutableStateOf((account.dailyLimit ?: DEFAULT_USER_DAILY_LIMIT).toString())
    }
    var expiresAtInput by remember(account.username) {
        mutableStateOf(AppsScriptBackendClient.formatExpiresAtIsoDate(account.expiresAt))
    }
    var isActive by remember(account.username) {
        mutableStateOf(account.status != AccountStatus.DISABLED)
    }
    var resetQuota by remember(account.username) { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.inputBg,
        unfocusedContainerColor = colors.inputBg,
        focusedBorderColor = colors.gold,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        title = {
            Text(
                text = "${copy.adminEditUserTitle} · ${account.username}",
                fontFamily = NotoSansKhmerFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = colors.goldText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = editedUsername,
                    onValueChange = {
                        editedUsername = it
                        validationError = null
                    },
                    singleLine = true,
                    label = { Text("Username", fontFamily = NotoSansKhmerFamily, fontSize = 11.sp) },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_edit_username_field")
                )

                OutlinedTextField(
                    value = editedPassword,
                    onValueChange = {
                        editedPassword = it
                        validationError = null
                    },
                    singleLine = true,
                    label = { Text("Password (leave blank to keep)", fontFamily = NotoSansKhmerFamily, fontSize = 11.sp) },
                    placeholder = { Text(copy.adminEditPwPlaceholder, fontFamily = NotoSansKhmerFamily, fontSize = 12.sp) },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_edit_password_field")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = dailyLimitInput,
                        onValueChange = {
                            dailyLimitInput = it.filter { ch -> ch.isDigit() }
                            validationError = null
                        },
                        singleLine = true,
                        label = { Text("Daily Limit", fontFamily = NotoSansKhmerFamily, fontSize = 11.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(0.85f)
                            .testTag("admin_edit_limit_field")
                    )
                    OutlinedTextField(
                        value = expiresAtInput,
                        onValueChange = {
                            expiresAtInput = it
                            validationError = null
                        },
                        singleLine = true,
                        label = { Text("Expires (YYYY-MM-DD)", fontFamily = NotoSansKhmerFamily, fontSize = 10.sp) },
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1.15f)
                            .testTag("admin_edit_expiry_field")
                    )
                }

                OutlinedButton(
                    onClick = {
                        expiresAtInput = AppsScriptBackendClient.formatExpiresAtIsoDate(
                            System.currentTimeMillis() + THIRTY_DAYS_MS
                        )
                    },
                    border = BorderStroke(1.dp, colors.gold.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "+30 Days from Today",
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp,
                        color = colors.goldText
                    )
                }

                Surface(
                    color = colors.inputBg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, colors.border)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isActive) "Account Active" else "Account Suspended",
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = if (isActive) colors.buyText else colors.sellText
                            )
                            Switch(
                                checked = isActive,
                                onCheckedChange = { isActive = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = OnBullionGold,
                                    checkedTrackColor = colors.gold
                                ),
                                modifier = Modifier.testTag("admin_edit_active_switch")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = resetQuota,
                                onCheckedChange = { resetQuota = it },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = colors.gold,
                                    checkmarkColor = OnBullionGold
                                ),
                                modifier = Modifier.testTag("admin_edit_reset_quota_checkbox")
                            )
                            Text(
                                text = "Reset Today's Signal Quota (0/${dailyLimitInput.ifBlank { "20" }})",
                                fontFamily = NotoSansKhmerFamily,
                                fontSize = 11.5.sp,
                                color = colors.textSecondary
                            )
                        }
                    }
                }

                validationError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.sellText
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanUser = editedUsername.trim()
                    val cleanPw = editedPassword.trim()
                    val lim = dailyLimitInput.trim().toIntOrNull() ?: DEFAULT_USER_DAILY_LIMIT
                    when {
                        cleanUser.length < 3 -> validationError = "Username must be at least 3 characters."
                        cleanPw.isNotEmpty() && cleanPw.length < 4 -> validationError = "Password must be at least 4 characters."
                        lim <= 0 -> validationError = "Daily limit must be at least 1."
                        else -> onSave(
                            cleanUser.takeIf { it != account.username },
                            cleanPw.takeIf { it.isNotBlank() },
                            lim,
                            isActive,
                            expiresAtInput.trim(),
                            resetQuota
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.gold,
                    contentColor = OnBullionGold
                ),
                modifier = Modifier.testTag("admin_save_user_button")
            ) {
                Text(
                    text = copy.adminSaveBtn,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = copy.cancel,
                    fontFamily = NotoSansKhmerFamily,
                    color = colors.textSecondary
                )
            }
        }
    )
}

@Composable
fun DeleteUserConfirmDialog(
    copy: TerminalCopy,
    account: TerminalAccount,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val colors = LocalTerminalColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        title = {
            Text(
                text = "${copy.adminDeleteConfirmTitle} (${account.username})",
                fontFamily = NotoSansKhmerFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = colors.sellText
            )
        },
        text = {
            Text(
                text = "Permanently delete ${account.username} from the Google Apps Script backend? This action cannot be undone.",
                fontFamily = NotoSansKhmerFamily,
                fontSize = 12.5.sp,
                color = colors.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.sell,
                    contentColor = colors.textPrimary
                ),
                modifier = Modifier.testTag("admin_delete_confirm_button")
            ) {
                Text(
                    text = copy.adminDeleteUserBtn,
                    fontFamily = NotoSansKhmerFamily,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = copy.cancel,
                    fontFamily = NotoSansKhmerFamily,
                    color = colors.textSecondary
                )
            }
        }
    )
}
