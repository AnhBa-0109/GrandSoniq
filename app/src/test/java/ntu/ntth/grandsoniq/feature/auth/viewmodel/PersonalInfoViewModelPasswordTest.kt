package ntu.ntth.grandsoniq.feature.auth.viewmodel

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import ntu.ntth.grandsoniq.R
import ntu.ntth.grandsoniq.core.locale.AppLocaleManager
import ntu.ntth.grandsoniq.core.model.User
import ntu.ntth.grandsoniq.core.network.CloudinaryImageUploader
import ntu.ntth.grandsoniq.core.network.NetworkMonitor
import ntu.ntth.grandsoniq.feature.auth.data.AuthRepository
import ntu.ntth.grandsoniq.feature.settings.data.DeviceSessionRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

@OptIn(ExperimentalCoroutinesApi::class)
class PersonalInfoViewModelPasswordTest {
    @Test
    fun rejectsInvalidNewPasswordsBeforeSendingAValidChange() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val submittedPasswords = mutableListOf<String>()
            val auth = object : AuthRepository by mock(AuthRepository::class.java) {
                override fun observeCurrentUser() = emptyFlow<User?>()

                override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
                    submittedPasswords.add(newPassword)
                    return Result.success(Unit)
                }
            }
            val locale = mock(AppLocaleManager::class.java).apply {
                `when`(getString(R.string.personal_info_password_same_err)).thenReturn("same")
                `when`(getString(R.string.auth_password_whitespace)).thenReturn("whitespace")
                `when`(getString(R.string.auth_password_characters)).thenReturn("characters")
                `when`(getString(R.string.auth_password_requirements)).thenReturn("requirements")
                `when`(getString(R.string.auth_password_too_long)).thenReturn("length")
                `when`(getString(R.string.personal_info_password_updated_msg)).thenReturn("updated")
            }
            val viewModel = PersonalInfoViewModel(
                auth,
                mock(DeviceSessionRepository::class.java),
                mock(CloudinaryImageUploader::class.java),
                mock(NetworkMonitor::class.java),
                locale
            )

            val oldPassword = "OldPass1!"
            val invalidPasswords = mapOf(
                oldPassword to "same",
                "New Pass1!" to "whitespace",
                "NewPass1! " to "whitespace",
                "New\tPass1!" to "whitespace",
                "Khánh123!" to "characters",
                "Kha\u0301nh123!" to "characters",
                "12345678" to "requirements",
                "newpass2!" to "requirements",
                "NEWPASS2!" to "requirements",
                "NewPass!!" to "requirements",
                "NewPass22" to "requirements",
                ("Aa1!" + "a".repeat(61)) to "length"
            )
            invalidPasswords.forEach { (password, error) ->
                viewModel.changePassword(oldPassword, password, password)
                assertEquals(error, viewModel.uiState.value.passwordError)
            }
            advanceUntilIdle()
            assertEquals(emptyList<String>(), submittedPasswords)

            listOf("Aa1!aa", "Aa1!" + "a".repeat(60)).forEach { password ->
                viewModel.changePassword(oldPassword, password, password)
                advanceUntilIdle()
            }
            assertEquals(listOf("Aa1!aa", "Aa1!" + "a".repeat(60)), submittedPasswords)
            assertNull(viewModel.uiState.value.passwordError)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
