package com.umang.chatapp.presentation.auth

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.navigation.NavController
import com.umang.chatapp.presentation.common.components.CheckSignedIn
import com.umang.chatapp.presentation.common.components.CommonProgressBar
import com.umang.chatapp.presentation.common.components.ShowEventToast
import com.umang.chatapp.presentation.common.components.navigateTo
import com.umang.chatapp.presentation.navigation.DestinationScreen
import com.umang.chatapp.ui.theme.Spacing

@Composable
fun SignUpScreen(navController: NavController, viewModel: AuthViewModel) {
    CheckSignedIn(viewModel, navController)
    ShowEventToast(viewModel.event.value)

    val focus = LocalFocusManager.current
    var phoneNumber by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    val submit = {
        focus.clearFocus()
        viewModel.register(phoneNumber, username, password)
    }

    AuthScaffold(
        title = "Create Account",
        subtitle = "Sign up to get started",
        footer = {
            AuthFooterLink(
                prompt = "Already have an account?",
                action = "Sign In",
                onClick = { navigateTo(navController, DestinationScreen.Login.route) }
            )
        }
    ) {
        AuthTextField(
            value = phoneNumber,
            onValueChange = { phoneNumber = it },
            label = "Phone number",
            leadingIcon = Icons.Default.Call,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) })
        )
        Spacer(modifier = Modifier.height(Spacing.Medium))
        AuthTextField(
            value = username,
            onValueChange = { username = it },
            label = "Username",
            leadingIcon = Icons.Default.AccountCircle,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) })
        )
        Spacer(modifier = Modifier.height(Spacing.Medium))
        AuthPasswordField(
            value = password,
            onValueChange = { password = it },
            label = "Password",
            leadingIcon = Icons.Default.Lock,
            isVisible = passwordVisible,
            onVisibilityToggle = { passwordVisible = !passwordVisible },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { submit() })
        )
        Spacer(modifier = Modifier.height(Spacing.ExtraLarge))
        AuthPrimaryButton(text = "Create Account", onClick = submit)
    }

    if (viewModel.inProgress.value) CommonProgressBar()
}
