package com.ucc.reserveosas.ui.auth

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ucc.reserveosas.Api
import com.ucc.reserveosas.R
import com.ucc.reserveosas.ui.components.AppIcons
import com.ucc.reserveosas.ui.components.MessageBox
import com.ucc.reserveosas.ui.theme.webColors

private const val PREFS = "ui"
private const val REMEMBER_KEY = "remember_email"

/**
 * Sign-in (Phase 2b), like the website's login page on a phone (views/auth/login.php, auth.css):
 * a white card on the cream page with the "Reserve[logo]SAS" mark, "Log in", Email and Password
 * fields with icons, "Remember my email" and "Forgot password?", and "Register here".
 * Forgot password and registration open the website's own pages.
 */
@Composable
fun SignInScreen(
    busy: Boolean,
    error: String?,
    notice: String?,
    onSignIn: (email: String, password: String) -> Unit,
    onScanQr: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    // "Remember my email" keeps the email on this phone only; the password is never stored.
    var email by rememberSaveable { mutableStateOf(prefs.getString(REMEMBER_KEY, null).orEmpty()) }
    var remember by rememberSaveable { mutableStateOf(prefs.contains(REMEMBER_KEY)) }
    var password by remember { mutableStateOf("") }   // Not saved in the instance state on purpose.
    var showPassword by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val uri = LocalUriHandler.current
    val web = MaterialTheme.webColors

    val submit = {
        focus.clearFocus()
        prefs.edit().apply { if (remember) putString(REMEMBER_KEY, email.trim()) else remove(REMEMBER_KEY) }.apply()
        onSignIn(email, password)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        // .auth-shell / .auth-card: white card, rounded, thin border.
        Surface(
            color = web.card,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, web.border),
            shadowElevation = 2.dp,
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
        ) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 24.dp)) {
                // .auth-card__logo: "Reserve" [emblem] "SAS"
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                ) {
                    Text("Reserve", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = if (web.isDark) Color.White else web.topBar)
                    Image(painterResource(R.drawable.logo_mark), contentDescription = "O", modifier = Modifier.size(48.dp).offset(y = (-3).dp))
                    Text("SAS", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = if (web.isDark) Color.White else web.topBar)
                }
                Text(
                    "Log in",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                )
                Text(
                    "Welcome back. Sign in to manage your activity requests.",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                    color = web.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                )

                if (error != null) {
                    MessageBox(error, isError = true, modifier = Modifier.padding(bottom = 16.dp))
                } else if (notice != null) {
                    MessageBox(notice, isError = false, modifier = Modifier.padding(bottom = 16.dp))
                }

                AuthLabel("Email")
                AuthField(
                    value = email,
                    onValueChange = { email = it },
                    icon = AppIcons.User,
                    enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                )
                Spacer(Modifier.height(16.dp))
                AuthLabel("Password")
                AuthField(
                    value = password,
                    onValueChange = { password = it },
                    icon = AppIcons.Lock,
                    enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (email.isNotBlank() && password.isNotEmpty()) submit() }),
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailing = {
                        TextButton(onClick = { showPassword = !showPassword }) {
                            Text(if (showPassword) "Hide" else "Show", color = web.activeText)
                        }
                    },
                )

                // .auth-row: Remember my email · Forgot password?
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f).clickable { remember = !remember },
                    ) {
                        Checkbox(
                            checked = remember,
                            onCheckedChange = { remember = it },
                            colors = CheckboxDefaults.colors(checkedColor = web.activeGreen),
                        )
                        Text("Remember my email", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(
                        "Forgot password?",
                        color = web.activeText,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.clickable { uri.openUri(Api.WEB_URL + "forgot-password") }.padding(vertical = 8.dp),
                    )
                }

                // .auth-btn: full width, 12px corners, bold.
                androidx.compose.material3.Button(
                    onClick = submit,
                    enabled = !busy && email.isNotBlank() && password.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = web.activeGreen,
                        contentColor = Color.White,
                        disabledContainerColor = web.activeGreen.copy(alpha = 0.5f),
                        disabledContentColor = Color.White,
                    ),
                    modifier = Modifier.fillMaxWidth().height(48.dp).padding(top = 0.dp),
                ) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(Modifier.size(10.dp))
                    }
                    Text(if (busy) "Signing in…" else "Log in", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }

                // .auth-footer-text
                Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
                    Text("Don't have an account? ", style = MaterialTheme.typography.bodyMedium, color = web.muted)
                    Text(
                        "Register here",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = web.activeText,
                        modifier = Modifier.clickable { uri.openUri(Api.WEB_URL + "register") },
                    )
                }
            }
        }

        // App only: guards and custodians check activity QR codes without an account.
        TextButton(onClick = onScanQr, modifier = Modifier.padding(top = 16.dp, bottom = 24.dp)) {
            Icon(AppIcons.Qr, null, tint = web.activeText, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text("Check an activity QR code", color = web.activeText, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** .auth-label: 0.9rem semibold, above the field. */
@Composable
private fun AuthLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

/** .auth-field: icon on the left, 1.5px border (#d3dbd6), 12px corners, green when focused. */
@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailing: (@Composable () -> Unit)? = null,
) {
    val web = MaterialTheme.webColors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        enabled = enabled,
        leadingIcon = { Icon(icon, null, tint = web.muted, modifier = Modifier.size(20.dp)) },
        trailingIcon = trailing,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = if (web.isDark) web.border else Color(0xFFD3DBD6),
            focusedBorderColor = web.activeGreen,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}
