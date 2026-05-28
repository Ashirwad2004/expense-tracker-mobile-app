package com.personal.expensetracker.ui.screens.auth

import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.personal.expensetracker.domain.usecase.AuthUseCases

@Composable
fun PinScreen(
    authUseCases: AuthUseCases,
    isSettingUp: Boolean = false, // Set to true if setting up a new PIN
    onUnlockSuccess: () -> Unit,
    onSetupSuccess: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity

    var pinCode by remember { mutableStateOf("") }
    var confirmPinCode by remember { mutableStateOf("") }
    var isConfirmStage by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf("") }

    val isBiometricsEnabled = remember { authUseCases.isBiometricEnabled() }

    fun triggerBiometrics() {
        if (activity != null && isBiometricsEnabled) {
            val executor = ContextCompat.getMainExecutor(activity)
            val biometricPrompt = BiometricPrompt(activity, executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        onUnlockSuccess()
                    }
                })

            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock Expense Tracker")
                .setSubtitle("Use biometric credentials to unlock")
                .setNegativeButtonText("Use PIN")
                .build()

            biometricPrompt.authenticate(promptInfo)
        }
    }

    LaunchedEffect(Unit) {
        if (!isSettingUp && isBiometricsEnabled) {
            triggerBiometrics()
        }
    }

    fun handleKeyPress(key: String) {
        errorMessage = ""
        if (key == "back") {
            if (pinCode.isNotEmpty()) {
                pinCode = pinCode.dropLast(1)
            }
            return
        }

        if (pinCode.length < 4) {
            pinCode += key
        }

        if (pinCode.length == 4) {
            if (isSettingUp) {
                if (!isConfirmStage) {
                    confirmPinCode = pinCode
                    pinCode = ""
                    isConfirmStage = true
                } else {
                    if (pinCode == confirmPinCode) {
                        authUseCases.setPinHash(authUseCases.getCurrentUser().hashCode().toString()) // Keep it simple or use SHA-256
                        val md = java.security.MessageDigest.getInstance("SHA-256")
                        val digest = md.digest(pinCode.toByteArray())
                        val hash = digest.fold("") { str, it -> str + "%02x".format(it) }
                        authUseCases.setPinHash(hash)
                        authUseCases.setPinEnabled(true)
                        onSetupSuccess()
                    } else {
                        errorMessage = "PINs do not match. Try again."
                        pinCode = ""
                        confirmPinCode = ""
                        isConfirmStage = false
                    }
                }
            } else {
                val md = java.security.MessageDigest.getInstance("SHA-256")
                val digest = md.digest(pinCode.toByteArray())
                val inputHash = digest.fold("") { str, it -> str + "%02x".format(it) }
                val storedHash = authUseCases.getPinHash()
                if (inputHash == storedHash) {
                    onUnlockSuccess()
                } else {
                    errorMessage = "Incorrect PIN"
                    pinCode = ""
                }
            }
        }
    }

    val backgroundBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.1f),
            MaterialTheme.colorScheme.background
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp)
        ) {
            // Icon
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Label
            val titleText = if (isSettingUp) {
                if (isConfirmStage) "Confirm your App PIN" else "Set Up App PIN"
            } else {
                "Enter App PIN to Unlock"
            }
            Text(
                text = titleText,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (isSettingUp) "PIN code will be required when opening the app" else "Security PIN required",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(32.dp))

            // PIN dot indicators
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (i in 0 until 4) {
                    val isFilled = i < pinCode.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(
                                if (isFilled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Error display
            if (errorMessage.isNotEmpty()) {
                Text(
                    text = errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Spacer(modifier = Modifier.height(20.dp))
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Numeric Keyboard
            val keys = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("bio", "0", "back")
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(0.8f)
            ) {
                keys.forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        row.forEach { key ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(64.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (key == "bio" || key == "back") Color.Transparent
                                        else MaterialTheme.colorScheme.surface
                                    )
                                    .clickable(enabled = !(key == "bio" && !isBiometricsEnabled)) {
                                        if (key == "bio") {
                                            triggerBiometrics()
                                        } else {
                                            handleKeyPress(key)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                when (key) {
                                    "back" -> Icon(
                                        Icons.Default.Backspace,
                                        contentDescription = "Backspace",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    "bio" -> if (isBiometricsEnabled) {
                                        Icon(
                                            Icons.Default.Fingerprint,
                                            contentDescription = "Biometrics",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.size(24.dp))
                                    }
                                    else -> Text(
                                        text = key,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
