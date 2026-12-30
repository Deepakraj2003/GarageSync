package com.garagesync.app.ui.screens

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import com.garagesync.app.data.logic.*
import com.garagesync.app.data.model.*
import com.garagesync.app.ui.GarageSyncViewModel
import com.garagesync.app.ui.components.*
import com.garagesync.app.ui.theme.*
import com.garagesync.app.util.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.delay

private const val RESEND_SECONDS = 30

@Composable
fun SignInScreen(viewModel: GarageSyncViewModel) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var creating by rememberSaveable { mutableStateOf(false) }
    var byPhone by rememberSaveable { mutableStateOf(false) }
    val busy by viewModel.isBusy.collectAsState()
    val ready = email.isNotBlank() && password.isNotBlank()

    BoxWithConstraints(Modifier.fillMaxSize().background(colors.hero).statusBarsPadding().imePadding()) {
        val viewport = maxHeight
        Column(Modifier.verticalScroll(rememberScrollState(), reverseScrolling = true).heightIn(min = viewport)) {
        CompositionLocalProvider(LocalContentColor provides Color.White) {
            Column(
                Modifier.fillMaxWidth().weight(1f).padding(start = 28.dp, end = 28.dp, top = 40.dp, bottom = 34.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Bottom),
            ) {
                Box(Modifier.size(68.dp).clip(RoundedCornerShape(22.dp)).background(Amber), contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.Car, size = 42, stroke = 1.9f, tint = Navy)
                }
                Column {
                    Figure("GarageSync", 42)
                    Label("Fuel, service and papers for every vehicle, in one place.", Modifier.padding(top = 8.dp), size = 18f, color = colors.heroMuted)
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp)).background(colors.card)
                .navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (byPhone) {
                PhoneSignIn(viewModel, busy) { byPhone = false }
                return@Column
            }
            Label(if (creating) "Create an account" else "Sign in", Modifier.padding(bottom = 4.dp), size = 24f, weight = 600)
            Field("Email", email, { email = it }, placeholder = "name@example.com", onPanel = true, keyboard = KeyboardType.Email)
            Field("Password", password, { password = it }, placeholder = if (creating) "At least 6 characters" else "Your password", onPanel = true, password = true)
            if (!creating) {
                TextTap(
                    "Forgot password?",
                    {
                        if (email.isBlank()) viewModel.showMessage("Enter your email first, then tap Forgot password.")
                        else viewModel.sendPasswordReset(email.trim())
                    },
                    Modifier.align(Alignment.End),
                )
            }
            FilledButton(
                if (creating) "Create account" else "Sign in",
                { if (creating) viewModel.signUp(email.trim(), password) else viewModel.signIn(email.trim(), password) },
                height = 58.dp, size = 17f, enabled = ready, busy = busy,
            )
            OutlineButton("Use phone number", Glyph.Phone, { byPhone = true })
            Row(
                Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).clickable { creating = !creating },
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Label(if (creating) "Have an account?" else "New here?", size = 16f, color = colors.muted)
                Label(if (creating) "Sign in" else "Create an account", size = 16f, weight = 600)
            }
        }
    }
    }
}

@Composable
private fun ColumnScope.PhoneSignIn(viewModel: GarageSyncViewModel, busy: Boolean, onUseEmail: () -> Unit) {
    val activity = LocalContext.current as FragmentActivity
    val sent by viewModel.phoneCode.collectAsState()
    var phone by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    val number = normalizePhone(phone)
    val current = sent
    BackHandler {
        if (current != null) viewModel.clearPhoneCode() else onUseEmail()
    }
    if (current == null) {
        Label("Sign in with phone", size = 24f, weight = 600)
        Label("We'll text you a 6-digit code. A new number starts a new account.", Modifier.padding(bottom = 4.dp), size = 16f, color = colors.muted)
        Field(
            "Phone number", phone, { phone = it }, placeholder = "98765 43210", onPanel = true, keyboard = KeyboardType.Phone,
            helper = "India (+91). Start with + for another country.",
        )
        FilledButton("Send code", { number?.let { viewModel.requestPhoneCode(activity, it) } }, height = 58.dp, size = 17f, enabled = number != null, busy = busy)
        TextTap("Use email instead", onUseEmail, Modifier.fillMaxWidth())
        return
    }
    var wait by remember(current.verificationId) { mutableIntStateOf(RESEND_SECONDS) }
    LaunchedEffect(current.verificationId) {
        code = ""
        while (wait > 0) {
            delay(1000)
            wait--
        }
    }
    Label("Enter the code", size = 24f, weight = 600)
    Label("Sent to ${current.phone}", Modifier.padding(bottom = 4.dp), size = 16f, color = colors.muted)
    Field("6-digit code", code, { code = it.filter(Char::isDigit).take(6) }, onPanel = true, keyboard = KeyboardType.Number)
    FilledButton("Sign in", { viewModel.submitPhoneCode(code) }, height = 58.dp, size = 17f, enabled = code.length == 6, busy = busy)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextTap("Change number", viewModel::clearPhoneCode)
        if (wait > 0) {
            Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) { Label("Send again in ${wait}s", size = 16f, color = colors.muted) }
        } else {
            TextTap("Send again", { viewModel.requestPhoneCode(activity, current.phone) })
        }
    }
}
