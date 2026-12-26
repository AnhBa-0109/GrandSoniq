package ntu.ntth.grandsoniq.feature.auth.viewmodel

import androidx.annotation.StringRes
import ntu.ntth.grandsoniq.R

@StringRes
internal fun newPasswordError(password: String): Int? = when {
    password.length > 64 -> R.string.auth_password_too_long
    password.any(Char::isWhitespace) -> R.string.auth_password_whitespace
    password.any { it !in '!'..'~' } -> R.string.auth_password_characters
    password.length < 6 -> R.string.auth_password_too_short
    password.none { it in 'A'..'Z' } ||
        password.none { it in 'a'..'z' } ||
        password.none { it in '0'..'9' } ||
        password.all { it.isLetterOrDigit() } -> R.string.auth_password_requirements
    else -> null
}
