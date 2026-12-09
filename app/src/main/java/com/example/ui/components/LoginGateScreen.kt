package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.UiLanguage
import com.example.ui.TerminalCopy
import com.example.ui.theme.BullionGold
import com.example.ui.theme.BullionGoldDeep
import com.example.ui.theme.LocalTerminalColors
import com.example.ui.theme.NotoSansKhmerFamily
import com.example.ui.theme.OnBullionGold

@Composable
fun LoginGateScreen(
    copy: TerminalCopy,
    isDarkTheme: Boolean,
    uiLanguage: UiLanguage,
    errorMessage: String?,
    isLoggingIn: Boolean = false,
    effectiveBackendUrl: String = "",
    onSaveBackendUrl: (String) -> String? = { null },
    onToggleTheme: () -> Unit,
    onSelectLanguage: (UiLanguage) -> Unit,
    onClearError: () -> Unit,
    onSignIn: (username: String, password: String) -> Unit,
    isLiveFxEnabled: Boolean = true,
    isLiveFxActive: Boolean = true,
    onToggleLiveFx: () -> Unit = {}
) {
    val colors = LocalTerminalColors.current
    val focusManager = LocalFocusManager.current

    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var showBackendUrlDialog by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.inputBg,
        unfocusedContainerColor = colors.inputBg,
        focusedBorderColor = colors.gold,
        unfocusedBorderColor = colors.border,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        cursorColor = colors.gold
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isDarkTheme) Color.Transparent else colors.background)
            .testTag("login_gate_screen")
    ) {
        // Subtle atmospheric backdrop overlay (live animated canvas renders directly behind in Dark Mode)
        if (isDarkTheme) {
            Image(
                painter = painterResource(id = R.drawable.img_terminal_hero_1796245581949),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.08f)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                colors.goldContainer.copy(alpha = 0.45f),
                                colors.background,
                                colors.background
                            )
                        )
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Utility Row: Language Switcher (ភាសាខ្មែរ / English) + Theme Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(11.dp))
                        .background(colors.card.copy(alpha = 0.92f))
                        .border(1.dp, colors.border, RoundedCornerShape(11.dp))
                        .padding(3.dp)
                        .testTag("login_language_switcher"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UiLanguage.entries.forEach { lang ->
                        val selected = lang == uiLanguage
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) colors.gold else Color.Transparent)
                                .clickable { onSelectLanguage(lang) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("login_lang_${lang.code}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = lang.label,
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = if (selected) OnBullionGold else colors.textSecondary
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isDarkTheme) {
                        Row(
                            modifier = Modifier
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isLiveFxEnabled) colors.goldContainer else colors.card)
                                .border(
                                    1.dp,
                                    if (isLiveFxEnabled) colors.gold.copy(alpha = 0.55f) else colors.border,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable(onClick = onToggleLiveFx)
                                .padding(horizontal = 10.dp)
                                .testTag("login_live_fx_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isLiveFxEnabled) Icons.Rounded.AutoAwesome else Icons.Rounded.Layers,
                                contentDescription = if (isLiveFxEnabled) "Switch to Static Dark Mode" else "Switch to Live FX Background",
                                tint = if (isLiveFxEnabled) colors.goldText else colors.textMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isLiveFxEnabled) "Live FX" else "Static",
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = if (isLiveFxEnabled) colors.goldText else colors.textSecondary
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.card)
                            .border(1.dp, colors.border, RoundedCornerShape(12.dp))
                            .clickable(onClick = onToggleTheme)
                            .testTag("login_theme_toggle"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = if (isDarkTheme) "Switch to Light Mode" else "Switch to Dark Mode",
                            tint = colors.goldText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Brand Crest & Creator Identity
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.widthIn(max = 460.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.linearGradient(listOf(BullionGold, BullionGoldDeep))
                        )
                        .padding(2.dp)
                ) {
                    AnimatedGifLogo(
                        gifResId = R.raw.xaut_logo_anim,
                        fallbackResId = R.drawable.ic_xaut_emblem,
                        contentDescription = "Xaut Signal Animated Crest",
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(18.dp))
                            .testTag("login_animated_logo")
                    )
                }

                Text(
                    text = "Xaut Signal 📈🪙",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            Brush.horizontalGradient(listOf(BullionGold, BullionGoldDeep))
                        )
                        .padding(horizontal = 10.dp, vertical = 3.5.dp)
                ) {
                    Text(
                        text = "By Hyakki D4R4",
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = OnBullionGold
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Glassmorphic Institutional Login Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                color = colors.card,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, colors.border),
                shadowElevation = if (isDarkTheme) 0.dp else 6.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.goldContainer)
                                .border(1.dp, colors.gold.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = colors.goldText,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = copy.loginTitle,
                                fontFamily = NotoSansKhmerFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.5.sp,
                                color = colors.textPrimary
                            )
                            Text(
                                text = copy.loginSubtitle,
                                fontFamily = NotoSansKhmerFamily,
                                fontSize = 11.5.sp,
                                color = colors.textSecondary
                            )
                        }
                        val hasBackend = effectiveBackendUrl.isNotBlank()
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { showBackendUrlDialog = true }
                                .testTag("login_backend_url_button"),
                            color = if (hasBackend) colors.buyContainer else colors.standbyContainer,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(
                                1.dp,
                                if (hasBackend) colors.buyBorder else colors.standbyBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (hasBackend) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                    contentDescription = copy.adminBackendUrlLabel,
                                    tint = if (hasBackend) colors.buyText else colors.standbyText,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (hasBackend) copy.backendConnectedBadge else copy.backendNotConfiguredBadge,
                                    fontFamily = NotoSansKhmerFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp,
                                    color = if (hasBackend) colors.buyText else colors.standbyText
                                )
                            }
                        }
                    }

                    // Bilingual Error Banner (Wrong Credentials / Disabled / 30-Day Expired)
                    AnimatedVisibility(
                        visible = !errorMessage.isNullOrBlank(),
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_error_banner"),
                            color = colors.sellContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, colors.sellBorder)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = colors.sellText,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .padding(top = 2.dp)
                                )
                                Text(
                                    text = errorMessage.orEmpty(),
                                    fontFamily = NotoSansKhmerFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 19.sp,
                                    color = colors.sellText,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Username Input
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = copy.usernameLabel,
                            fontFamily = NotoSansKhmerFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = colors.textSecondary
                        )
                        OutlinedTextField(
                            value = username,
                            onValueChange = {
                                username = it
                                onClearError()
                            },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = colors.goldText,
                                    modifier = Modifier.size(19.dp)
                                )
                            },
                            placeholder = {
                                Text(
                                    text = copy.usernamePlaceholder,
                                    fontFamily = NotoSansKhmerFamily,
                                    fontSize = 12.5.sp,
                                    color = colors.textMuted
                                )
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Ascii,
                                imeAction = ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) }
                            ),
                            shape = RoundedCornerShape(13.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_username_input")
                        )
                    }

                    // Password Input with Show / Hide Toggle
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = copy.passwordLabel,
                            fontFamily = NotoSansKhmerFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = colors.textSecondary
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                onClearError()
                            },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = colors.goldText,
                                    modifier = Modifier.size(19.dp)
                                )
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.testTag("login_password_visibility_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) {
                                            Icons.Rounded.VisibilityOff
                                        } else {
                                            Icons.Rounded.Visibility
                                        },
                                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                        tint = colors.textSecondary
                                    )
                                }
                            },
                            placeholder = {
                                Text(
                                    text = copy.passwordPlaceholder,
                                    fontFamily = NotoSansKhmerFamily,
                                    fontSize = 12.5.sp,
                                    color = colors.textMuted
                                )
                            },
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    onSignIn(username, password)
                                }
                            ),
                            shape = RoundedCornerShape(13.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_password_input")
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Primary Gold Sign In Button
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            onSignIn(username, password)
                        },
                        enabled = !isLoggingIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .shimmerGoldBorder(
                                shape = RoundedCornerShape(14.dp),
                                enabled = isLiveFxActive && !isLoggingIn,
                                borderWidth = 1.6.dp
                            )
                            .testTag("login_submit_button"),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = OnBullionGold
                        )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(listOf(BullionGold, BullionGoldDeep))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isLoggingIn) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.2.dp,
                                        color = OnBullionGold
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Login,
                                        contentDescription = null,
                                        tint = OnBullionGold,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Text(
                                    text = if (isLoggingIn) copy.signingInBtn else copy.signInBtn,
                                    fontFamily = NotoSansKhmerFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.5.sp,
                                    color = OnBullionGold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = copy.loginFooterNote,
                fontFamily = NotoSansKhmerFamily,
                fontSize = 11.5.sp,
                color = colors.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .padding(horizontal = 8.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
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
                    }
                    err
                }
            )
        }
    }
}

@Composable
fun BackendUrlConfigDialog(
    copy: TerminalCopy,
    initialUrl: String,
    onDismiss: () -> Unit,
    onSave: (String) -> String?
) {
    val colors = LocalTerminalColors.current
    var urlInput by remember(initialUrl) { mutableStateOf(initialUrl) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardElevated,
        title = {
            Text(
                text = copy.adminBackendUrlLabel,
                fontFamily = NotoSansKhmerFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = colors.goldText
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Paste your deployed Google Apps Script Web App URL (https://script.google.com/macros/s/.../exec). Saved globally for all users.",
                    fontFamily = NotoSansKhmerFamily,
                    fontSize = 11.5.sp,
                    color = colors.textSecondary
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = {
                        urlInput = it
                        errorMsg = null
                    },
                    singleLine = false,
                    maxLines = 3,
                    placeholder = {
                        Text(
                            text = "https://script.google.com/macros/s/.../exec",
                            fontFamily = NotoSansKhmerFamily,
                            fontSize = 11.5.sp,
                            color = colors.textMuted
                        )
                    },
                    isError = errorMsg != null,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.inputBg,
                        unfocusedContainerColor = colors.inputBg,
                        focusedBorderColor = colors.gold,
                        unfocusedBorderColor = colors.border,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backend_url_input")
                )
                errorMsg?.let { err ->
                    Text(
                        text = err,
                        fontFamily = NotoSansKhmerFamily,
                        fontSize = 11.sp,
                        color = colors.sellText
                    )
                }
                TextButton(
                    onClick = {
                        urlInput = com.example.data.AppsScriptBackendClient.DEFAULT_APPS_SCRIPT_URL
                        errorMsg = null
                    },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("backend_url_reset_default_button")
                ) {
                    Text(
                        text = "Reset to Built-in Default /exec URL",
                        fontFamily = NotoSansKhmerFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp,
                        color = colors.goldText
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val err = onSave(urlInput)
                    if (err != null) {
                        errorMsg = err
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.gold,
                    contentColor = OnBullionGold
                ),
                modifier = Modifier.testTag("backend_url_save_button")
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
