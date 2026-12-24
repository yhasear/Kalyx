package com.kalyx.app.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kalyx.app.ui.theme.*

@Composable
fun AuthScreen(
    onAuthenticated: () -> Unit,
    vm: AuthViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 48.dp),
            verticalArrangement = Arrangement.Center
        ) {
            // Wordmark & Tagline
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(ElectricIndigo, shape = KalyxShapes.extraSmall)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "KALYX",
                    style = KalyxTypography.displaySmall.copy(letterSpacing = 2.sp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Quietly fast. Privately yours.",
                style = KalyxTypography.bodyMedium.copy(color = TextSecondary)
            )

            Spacer(Modifier.height(36.dp))

            // Obsidian Auth Card
            Surface(
                color = SurfaceCarbon,
                shape = BentoTileShape,
                border = BorderStroke(HairlineStrokeWidth, HairlineBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = if (state.isRegisterMode) "Create identity" else "Sign in",
                        style = KalyxTypography.headlineSmall
                    )

                    AnimatedVisibility(
                        visible = state.isRegisterMode,
                        enter = expandVertically(KalyxMotion.smoothSpring()) + fadeIn(),
                        exit = shrinkVertically(KalyxMotion.smoothSpring()) + fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            KalyxTextField(
                                value = state.username,
                                onValueChange = vm::onUsernameChange,
                                label = "Handle",
                                placeholder = "@yasir",
                                isMono = true
                            )
                            KalyxTextField(
                                value = state.displayName,
                                onValueChange = vm::onDisplayNameChange,
                                label = "Display name",
                                placeholder = "Yasir"
                            )
                        }
                    }

                    KalyxTextField(
                        value = state.email,
                        onValueChange = vm::onEmailChange,
                        label = "Email",
                        placeholder = "you@domain.com",
                        keyboardType = KeyboardType.Email
                    )

                    KalyxTextField(
                        value = state.password,
                        onValueChange = vm::onPasswordChange,
                        label = "Password",
                        placeholder = "••••••••",
                        keyboardType = KeyboardType.Password,
                        isPassword = true
                    )

                    if (state.errorMessage != null) {
                        Text(
                            text = state.errorMessage!!,
                            style = KalyxTypography.bodyMedium.copy(color = ErrorRose, fontSize = 12.sp)
                        )
                    }

                    Spacer(Modifier.height(4.dp))

                    Button(
                        onClick = { vm.submit(onAuthenticated) },
                        enabled = !state.isLoading,
                        shape = InputBarShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricIndigo,
                            contentColor = TextPrimary,
                            disabledContainerColor = ElectricIndigo.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        if (state.isLoading) {
                            CircularProgressIndicator(
                                color = TextPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text(
                                text = if (state.isRegisterMode) "Claim Handle" else "Continue",
                                style = KalyxTypography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (state.isRegisterMode) "Already have an account? " else "New to Kalyx? ",
                    style = KalyxTypography.bodyMedium
                )
                Text(
                    text = if (state.isRegisterMode) "Sign in" else "Claim @username",
                    style = KalyxTypography.bodyMedium.copy(
                        color = CyanPulse,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = Modifier.clickable { vm.toggleMode() }
                )
            }
        }
    }
}

@Composable
private fun KalyxTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    isMono: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label.uppercase(),
            style = KalyxMono.Timestamp.copy(color = TextSecondary, letterSpacing = 1.sp)
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            placeholder = {
                Text(
                    text = placeholder,
                    style = if (isMono) KalyxMono.Handle.copy(color = TextMuted)
                    else KalyxTypography.bodyLarge.copy(color = TextMuted)
                )
            },
            textStyle = if (isMono) KalyxMono.Handle.copy(color = TextPrimary, fontSize = 14.sp)
            else KalyxTypography.bodyLarge,
            visualTransformation = if (isPassword) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = InputBarShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SurfaceGraphite,
                unfocusedContainerColor = SurfaceGraphite,
                focusedBorderColor = ElectricIndigo,
                unfocusedBorderColor = HairlineBorder,
                cursorColor = CyanPulse,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
