package com.ucc.reserveosas

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.gson.Gson
import com.ucc.reserveosas.ui.theme.ReserveOSASTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ReserveOSASTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    SignInTest(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

/**
 * Step 4 check: signs in to the live API and shows who is signed in.
 * Temporary: the real sign-in screen replaces it.
 */
@Composable
fun SignInTest(modifier: Modifier = Modifier) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("ReserveOSAS API test")
        OutlinedTextField(
            value = email, onValueChange = { email = it },
            label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = password, onValueChange = { password = it },
            label = { Text("Password") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth()
        )
        Button(
            enabled = !busy && email.isNotBlank() && password.isNotBlank(),
            onClick = {
                busy = true
                result = "Signing in..."
                scope.launch {
                    result = try {
                        val res = Api.service.login(LoginBody(email.trim(), password))
                        if (res.isSuccessful) {
                            Api.token = res.body()?.data?.token
                            val me = Api.service.me().body()?.data
                            "Signed in as ${me?.full_name} (${me?.role_label})"
                        } else {
                            // Errors come back as {ok:false, error:{code, message}}.
                            val err = Gson().fromJson(res.errorBody()?.string(), ApiResult::class.java)?.error
                            "Error ${res.code()}: ${err?.message ?: "unknown"}"
                        }
                    } catch (e: Exception) {
                        "Could not reach the server: ${e.message}"
                    } finally {
                        busy = false
                    }
                }
            }
        ) { Text("Sign in") }
        Text(result)
    }
}
