package ntu.ntth.grandsoniq.feature.auth.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import ntu.ntth.grandsoniq.ui.theme.GrandSoniqTheme

@Preview(name = "Premium — Chọn gói", widthDp = 390, heightDp = 844)
@Composable
private fun SubscriptionPlanPreview() {
    GrandSoniqTheme(darkTheme = true) {
        SubscriptionContent(
            demoAvailable = true,
            isPremium = false,
            onConfirm = {},
            onBack = {},
            signedIn = true,
            onSignIn = {}
        )
    }
}

@Preview(name = "Premium — Đã kích hoạt", widthDp = 390, heightDp = 844)
@Composable
private fun SubscriptionActivatedPreview() {
    GrandSoniqTheme(darkTheme = true) {
        SubscriptionContent(
            demoAvailable = true,
            isPremium = true,
            onConfirm = {},
            onBack = {},
            signedIn = true,
            onSignIn = {}
        )
    }
}
