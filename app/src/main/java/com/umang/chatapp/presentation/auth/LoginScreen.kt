package com.umang.chatapp.presentation.auth

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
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
fun LoginScreen(navController: NavController, viewModel: AuthViewModel) {
    CheckSignedIn(viewModel, navController)
    ShowEventToast(viewModel.event.value)

    val focus = LocalFocusManager.current
    var identifier by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    val submit = {
        focus.clearFocus()
        viewModel.logIn(identifier, password)
    }

    AuthScaffold(
        title = "Welcome Back",
        subtitle = "Sign in to continue",
        footer = {
            AuthFooterLink(
                prompt = "New here?",
                action = "Create an account",
                onClick = { navigateTo(navController, DestinationScreen.SignUp.route) }
            )
        }
    ) {
        AuthTextField(
            value = identifier,
            onValueChange = { identifier = it },
            label = "Phone number or username",
            leadingIcon = Icons.Default.AccountCircle,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) })
        )
        Spacer(modifier = Modifier.height(Spacing.Default))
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
        AuthPrimaryButton(text = "Sign In", onClick = submit)
    }

    if (viewModel.inProgress.value) CommonProgressBar()
}
