package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.ui.components.LocalAdaptiveLayout
import com.example.ui.components.RelayCardDivider
import com.example.ui.components.RelayGroupedRow
import com.example.ui.components.RelayOutlinedButton
import com.example.ui.components.RelayPredictiveBackContainer
import com.example.ui.components.RelayPrimaryButton
import com.example.ui.components.RelaySectionEyebrow
import com.example.ui.components.RelaySolidCard
import com.example.ui.theme.ProvideRelayScaledDensity
import com.example.ui.theme.RelayTypeTokens

private const val DEV_NAME = "Shubham Gupta"
private const val DEV_GITHUB_URL = "https://github.com/shubham-8609"
private const val DEV_TELEGRAM_HANDLE = "@codeleg"
private const val DEV_TELEGRAM_URL = "https://t.me/codeleg"
private const val DEV_EMAIL = "shubhamgupta8609@gmail.com"
private const val POLICY_UPDATED_DATE = "December 19, 2026"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(
    userEmail: String? = null,
    onFeedback: (String) -> Unit = {},
    onDeleteAccount: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val adaptive = LocalAdaptiveLayout.current
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    val versionLabel = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})"
    val predefinedSupportMessage = buildString {
        append("Hi Shubham, I'm reaching out about RelayDo ($versionLabel) ")
        append("on Android ${Build.VERSION.RELEASE} (${Build.MANUFACTURER} ${Build.MODEL}).\n\n")
        append("Type: [Bug Report / Feature Idea / Account Help]\n")
        append("Details:\n")
    }

    var expandedDocKey by rememberSaveable { mutableStateOf<String?>(null) }
    fun toggleDoc(key: String) {
        expandedDocKey = if (expandedDocKey == key) null else key
    }

    RelayPredictiveBackContainer(onBack = onBack) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("about_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    title = {
                        Text(
                            text = "About RelayDo",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = adaptive.horizontalPadding, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. App Overview & Live Version Hero Card
                    RelaySolidCard(
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RelayCircularLogoBadge(modifier = Modifier.size(68.dp))
                            Text(
                                text = "RelayDo",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape
                            ) {
                                Text(
                                    text = "$versionLabel • ${BuildConfig.BUILD_TYPE.uppercase()}",
                                    style = RelayTypeTokens.TabularCaption.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = "RelayDo helps Duos and Squads pass tasks effortlessly with exact completion timestamps, persistent overdue nudges, QR/code team invites, real-time activity feeds, and interactive home-screen widgets.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Package: ${BuildConfig.APPLICATION_ID}",
                                style = RelayTypeTokens.TabularCaption,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // 2. Developer Contact & Issue Reporting
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RelaySectionEyebrow("Developer & Support")
                        RelaySolidCard {
                            RelayGroupedRow(
                                icon = Icons.Outlined.PersonOutline,
                                title = DEV_NAME,
                                subtitle = "Independent Android Developer • Creator of RelayDo",
                                iconTint = MaterialTheme.colorScheme.primary,
                                showChevron = false
                            )
                            RelayCardDivider()
                            RelayGroupedRow(
                                icon = Icons.AutoMirrored.Rounded.Send,
                                title = "Telegram",
                                subtitle = "$DEV_TELEGRAM_HANDLE • Quick bugs, questions & feedback",
                                iconTint = MaterialTheme.colorScheme.secondary,
                                onClick = {
                                    openTelegramWithMessage(context, predefinedSupportMessage, onFeedback)
                                }
                            )
                            RelayCardDivider()
                            RelayGroupedRow(
                                icon = Icons.Outlined.Email,
                                title = "Gmail",
                                subtitle = DEV_EMAIL,
                                iconTint = MaterialTheme.colorScheme.tertiary,
                                onClick = {
                                    openSupportEmail(
                                        context = context,
                                        subject = "RelayDo Feedback / Issue ($versionLabel)",
                                        body = predefinedSupportMessage,
                                        onFeedback = onFeedback
                                    )
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RelayPrimaryButton(
                                onClick = {
                                    openSupportEmail(
                                        context = context,
                                        subject = "RelayDo Bug Report ($versionLabel)",
                                        body = predefinedSupportMessage,
                                        onFeedback = onFeedback
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("about_email_support_btn")
                            ) {
                                Icon(Icons.Outlined.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Email Issue", maxLines = 1)
                            }
                            RelayOutlinedButton(
                                onClick = {
                                    openTelegramWithMessage(context, predefinedSupportMessage, onFeedback)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("about_telegram_support_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Telegram", maxLines = 1)
                            }
                        }
                        Text(
                            text = "Found a bug or have an idea? Reach out on Telegram or Gmail — predefined diagnostics are attached automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }

                    // 3. Google Play Store Documentation & Legal
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RelaySectionEyebrow("Legal & Play Store Disclosures")
                        AboutDocumentCard(
                            icon = Icons.Outlined.PrivacyTip,
                            title = "Privacy Policy",
                            subtitle = "Last updated $POLICY_UPDATED_DATE",
                            body = PRIVACY_POLICY_TEXT,
                            expanded = expandedDocKey == "privacy",
                            onToggle = { toggleDoc("privacy") },
                            onCopy = {
                                copyPlainText(context, "RelayDo Privacy Policy", PRIVACY_POLICY_TEXT)
                                onFeedback("Privacy Policy copied")
                            }
                        )
                        AboutDocumentCard(
                            icon = Icons.Outlined.Gavel,
                            title = "Terms & Conditions",
                            subtitle = "User conduct, teams & service scope",
                            body = TERMS_AND_CONDITIONS_TEXT,
                            expanded = expandedDocKey == "terms",
                            onToggle = { toggleDoc("terms") },
                            onCopy = {
                                copyPlainText(context, "RelayDo Terms & Conditions", TERMS_AND_CONDITIONS_TEXT)
                                onFeedback("Terms & Conditions copied")
                            }
                        )
                        AboutDocumentCard(
                            icon = Icons.Outlined.Security,
                            title = "Data Safety & Permissions",
                            subtitle = "Play Store permission disclosures",
                            body = DATA_SAFETY_TEXT,
                            expanded = expandedDocKey == "datasafety",
                            onToggle = { toggleDoc("datasafety") },
                            onCopy = {
                                copyPlainText(context, "RelayDo Data Safety", DATA_SAFETY_TEXT)
                                onFeedback("Data Safety summary copied")
                            }
                        )
                        AboutDocumentCard(
                            icon = Icons.Outlined.DeleteSweep,
                            title = "Account & Data Deletion",
                            subtitle = "How to request full account removal",
                            body = DATA_DELETION_TEXT,
                            expanded = expandedDocKey == "deletion",
                            onToggle = { toggleDoc("deletion") },
                            onCopy = {
                                copyPlainText(context, "RelayDo Data Deletion Policy", DATA_DELETION_TEXT)
                                onFeedback("Data deletion details copied")
                            },
                            extraActionLabel = if (onDeleteAccount != null) "Delete Account Now" else "Request Deletion by Email",
                            onExtraAction = {
                                if (onDeleteAccount != null) {
                                    showDeleteConfirm = true
                                } else {
                                    openSupportEmail(
                                        context = context,
                                        subject = "RelayDo Account & Data Deletion Request",
                                        body = "Hi Shubham,\n\nPlease permanently delete my RelayDo account and associated personal data (profile, tasks, and push token).\n\nSigned-in Google Email: \nApp Version: $versionLabel\n",
                                        onFeedback = onFeedback
                                    )
                                }
                            }
                        )
                        AboutDocumentCard(
                            icon = Icons.Outlined.Description,
                            title = "Open Source Licenses",
                            subtitle = "Libraries & third-party notices",
                            body = OPEN_SOURCE_LICENSES_TEXT,
                            expanded = expandedDocKey == "licenses",
                            onToggle = { toggleDoc("licenses") },
                            onCopy = {
                                copyPlainText(context, "RelayDo Open Source Notices", OPEN_SOURCE_LICENSES_TEXT)
                                onFeedback("Open source notices copied")
                            }
                        )
                    }

                    Text(
                        text = "© 2026 $DEV_NAME • RelayDo $versionLabel",
                        style = RelayTypeTokens.TabularCaption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    )
                }
            }
        }
    }

    if (showDeleteConfirm && onDeleteAccount != null) {
        val confirmPhrase = remember(userEmail) {
            userEmail?.trim()?.takeIf { it.isNotEmpty() } ?: "DELETE"
        }
        DeleteAccountVerificationDialog(
            confirmPhrase = confirmPhrase,
            isEmailPhrase = !userEmail.isNullOrBlank(),
            onConfirm = {
                showDeleteConfirm = false
                onDeleteAccount()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

/**
 * GitHub-style danger-zone confirmation modal requiring the user to type their exact email
 * (or "DELETE" if unavailable) before enabling account deletion.
 */
@Composable
private fun DeleteAccountVerificationDialog(
    confirmPhrase: String,
    isEmailPhrase: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var typedValue by rememberSaveable(confirmPhrase) { mutableStateOf("") }
    val matches = typedValue.trim().equals(confirmPhrase, ignoreCase = isEmailPhrase)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ProvideRelayScaledDensity(contentColor = MaterialTheme.colorScheme.onSurface) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 24.dp,
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header row (title + close button)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Delete RelayDo account",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("delete_account_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    RelayCardDivider()

                    // Centered icon & account identifier (mirrors GitHub confirmation card)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.errorContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteSweep,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = confirmPhrase,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "This permanently deletes your profile, push token, and local reminders. This action cannot be undone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    RelayCardDivider()

                    // Confirmation input & disabled-until-matched destructive button
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "To confirm, type \"$confirmPhrase\" in the box below",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedTextField(
                            value = typedValue,
                            onValueChange = { typedValue = it },
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = confirmPhrase,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            isError = typedValue.isNotEmpty() && !matches,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = if (matches) MaterialTheme.colorScheme.error else Color(0xFFD95B2B),
                                unfocusedBorderColor = if (matches) MaterialTheme.colorScheme.error else Color(0xFFB34C24),
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("delete_account_confirm_input")
                        )
                        Button(
                            onClick = onConfirm,
                            enabled = matches,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                disabledContentColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("delete_account_confirm_button")
                        ) {
                            Text(
                                text = "Delete this account",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RelayCircularLogoBadge(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    Canvas(modifier = modifier) {
        val d = size.minDimension
        val r = d * 0.5f
        val s = d / 108f
        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(primary, tertiary),
                start = Offset.Zero,
                end = Offset(d, d)
            ),
            radius = r,
            center = Offset(r, r)
        )
        drawRoundRect(
            color = Color(0x3DFFFFFF),
            topLeft = Offset(31f * s, 37f * s),
            size = Size(44f * s, 34f * s),
            cornerRadius = CornerRadius(7f * s, 7f * s)
        )
        val glyph = Path().apply {
            moveTo(50.5f * s, 31f * s)
            lineTo(74.5f * s, 45f * s)
            cubicTo(77.2f * s, 46.6f * s, 77.2f * s, 50.5f * s, 74.5f * s, 52.1f * s)
            lineTo(50.5f * s, 66.1f * s)
            cubicTo(47.8f * s, 67.7f * s, 44.5f * s, 65.7f * s, 44.5f * s, 62.6f * s)
            lineTo(44.5f * s, 55.2f * s)
            lineTo(33.5f * s, 61.6f * s)
            cubicTo(31.5f * s, 62.8f * s, 29f * s, 61.3f * s, 29f * s, 59f * s)
            lineTo(29f * s, 38.1f * s)
            cubicTo(29f * s, 35.8f * s, 31.5f * s, 34.3f * s, 33.5f * s, 35.5f * s)
            lineTo(44.5f * s, 41.9f * s)
            lineTo(44.5f * s, 34.5f * s)
            cubicTo(44.5f * s, 31.4f * s, 47.8f * s, 29.4f * s, 50.5f * s, 31f * s)
            close()
        }
        drawPath(glyph, color = Color.White)
        drawCircle(color = Color(0xFFB7F7D8), radius = 6.5f * s, center = Offset(72.5f * s, 71.5f * s))
    }
}

@Composable
private fun AboutDocumentCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    body: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onCopy: () -> Unit,
    extraActionLabel: String? = null,
    onExtraAction: (() -> Unit)? = null
) {
    val chevronDeg by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(220),
        label = "aboutDocChevron"
    )
    RelaySolidCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(chevronDeg)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(130))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RelayCardDivider()
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RelayOutlinedButton(
                            onClick = onCopy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Copy", maxLines = 1)
                        }
                        if (extraActionLabel != null && onExtraAction != null) {
                            RelayPrimaryButton(
                                onClick = onExtraAction,
                                modifier = Modifier.weight(1.4f)
                            ) {
                                Text(extraActionLabel, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun openTelegramWithMessage(context: Context, message: String, onFeedback: (String) -> Unit) {
    val encoded = Uri.encode(message)
    val url = "$DEV_TELEGRAM_URL?text=$encoded"
    copyPlainText(context, "RelayDo Support Message", message)
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        onFeedback("Copied message & handle $DEV_TELEGRAM_HANDLE")
    }
}

private fun openSupportEmail(
    context: Context,
    subject: String,
    body: String,
    onFeedback: (String) -> Unit
) {
    val uri = Uri.parse(
        "mailto:$DEV_EMAIL?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"
    )
    runCatching {
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        copyPlainText(context, "RelayDo Support Email", "$DEV_EMAIL\n\n$subject\n\n$body")
        onFeedback("Email app unavailable — copied $DEV_EMAIL & draft message")
    }
}

private fun copyPlainText(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

private val PRIVACY_POLICY_TEXT = """
RelayDo Privacy Policy
Effective & Updated: $POLICY_UPDATED_DATE

1. Information We Collect
• Account Data (Google Sign-In): Display name, email address, and profile photo URL provided by Google Credential Manager / Firebase Auth.
• Team & Task Data: Team names, membership UIDs/names, invite codes, task titles, descriptions, categories, due timestamps, response/completion events, and activity notifications stored in Google Cloud Firestore.
• Push Notification Token: Optional Firebase Cloud Messaging (FCM) token used exclusively to send task alerts and overdue nudges.
• Local Device Preferences: Theme mode, scaling, glass/motion preferences, widget task snapshot, and local alarm schedules stored privately on your device (SharedPreferences).

2. Camera, Calendar & Shared Media
• Camera permission is requested strictly on-device when scanning a teammate's QR code. Frames are decoded locally using ZXing and are never uploaded, stored, or shared.
• Calendar access (READ_CALENDAR / WRITE_CALENDAR) is strictly optional and used only when you turn on Google Calendar Sync in Settings. Events and conflict checks stay directly on your device's synced calendar provider without sending private calendar entries to RelayDo servers.
• Shared screenshots ("Relay This") stay in private device cache and are processed locally with on-device ML Kit text recognition; screenshots are never uploaded to RelayDo servers.

3. How We Use Information
• To authenticate your account, sync teams and tasks in real time, deliver lockscreen reminders/nudges, calculate completion metrics, and render home-screen widgets.
• RelayDo displays NO third-party ads and NEVER sells, rents, or brokers your personal data.

4. Third-Party Services
• Google Firebase Authentication, Cloud Firestore, and Firebase Cloud Messaging (governed by Google's Privacy Policy).

5. Security & Retention
• Data is encrypted in transit (TLS) and protected by per-user and per-team Cloud Firestore Security Rules. Soft-deleted tasks stay archived for team audit visibility until removed.

6. Children's Privacy
• RelayDo is not intended for children under 13 and does not knowingly collect data from children under 13.

7. Contact
• Developer: $DEV_NAME
• Email: $DEV_EMAIL
• Telegram: $DEV_TELEGRAM_HANDLE
• GitHub: $DEV_GITHUB_URL
""".trimIndent()

private val TERMS_AND_CONDITIONS_TEXT = """
RelayDo Terms & Conditions
Effective & Updated: $POLICY_UPDATED_DATE

1. Acceptance of Terms
By signing in or using RelayDo, you agree to these Terms and the Privacy Policy.

2. Accounts & Responsibility
You sign in using your Google account and are responsible for keeping your device secure and for tasks/messages you post inside teams.

3. Teams, Invite Codes & Moderation
• Team creators/owners manage team invite codes, can revoke or rotate codes at any time, and may remove members or delete the team.
• Do not share harassing, unlawful, abusive, or misleading task content.

4. Service Availability
RelayDo relies on Firebase cloud services and your internet connection. While designed for reliability with offline caching and local reminders, uninterrupted delivery of push notifications cannot be guaranteed on all OEM battery-saving environments.

5. Intellectual Property
The RelayDo name, visual artwork, and source code remain owned by $DEV_NAME. Open-source dependencies remain under their respective licenses.

6. Disclaimer & Liability
RelayDo is provided "as is" without warranties of any kind. To the maximum extent permitted by law, the developer is not liable for indirect damages, missed deadlines, or data loss.

7. Termination & Updates
You may stop using RelayDo at any time and request account deletion via $DEV_EMAIL. These terms may be updated as features evolve.
""".trimIndent()

private val DATA_SAFETY_TEXT = """
Google Play Data Safety & Permissions Summary

• Data Collected: Name, Email address, User IDs, Profile photo URL, App interactions (tasks/teams/timestamps), Device token (FCM).
• Data Shared with Third Parties for Marketing/Ads: None.
• Encrypted in Transit: Yes (HTTPS / TLS via Google Firebase).
• Ads / Tracking SDKs: None.

Android Permissions Explained:
• INTERNET / ACCESS_NETWORK_STATE: Sync teams, tasks, and show offline alerts.
• POST_NOTIFICATIONS: Deliver assigned-task alerts, nudges, and reminders.
• CAMERA (Optional): On-device QR code scanning to join teams (no images saved or uploaded).
• READ_CALENDAR / WRITE_CALENDAR (Optional): On-device two-way sync and conflict warnings when Google Calendar Sync is enabled.
• RECEIVE_BOOT_COMPLETED: Re-arms local overdue reminders (inexact AlarmManager) and WorkManager checks after device reboot.
• FOREGROUND_SERVICE_REMOTE_MESSAGING: Optional Always-On Instant Sync toggle in Settings.
• WAKE_LOCK / VIBRATE: Brief notification wakeup and haptic alert feedback.
""".trimIndent()

private val DATA_DELETION_TEXT = """
Account & Data Deletion Policy

You can permanently delete your RelayDo account and personal profile data right inside the app or by email:

1. Use "Delete Account Now" inside this card to immediately delete your user profile document, clear your push token, cancel all local reminders, and remove your Firebase Auth account (Google may ask for a fresh sign-in for security).
2. Signing out clears local reminders, notification caches, Calendar bindings, share drafts, and home-screen widget snapshots immediately.
3. Alternatively, email $DEV_EMAIL from your registered Google address to request removal within 30 days. Shared team task records may be anonymized to preserve teammates' historical audit logs.
""".trimIndent()

private val OPEN_SOURCE_LICENSES_TEXT = """
RelayDo incorporates open-source software licensed under Apache 2.0 / MIT:

• Jetpack Compose, Material 3, AndroidX Lifecycle, WorkManager & ProfileInstaller (Apache 2.0)
• Kotlin & kotlinx.coroutines (Apache 2.0)
• Google Firebase Auth, Cloud Firestore & Messaging (Apache 2.0)
• Google Play Services ML Kit Text Recognition (on-device OCR, Apache 2.0 / Google APIs ToS)
• AndroidX Credentials & Google Identity (Apache 2.0)
• Coil Image Loading (Apache 2.0)
• ZXing Core QR Engine (Apache 2.0)
• Kyant0 Backdrop & Shapes (Apache 2.0)
• Material Color Utilities / MaterialKolor (Apache 2.0)
""".trimIndent()
