content = """package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TermsAndConditionsScreen(onNavigateBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Terms & Conditions", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Terms and Conditions for RadioLog Pro",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = "Effective Date: August 29, 2026\\nLast Updated: September 2026",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            PolicySection(
                title = "1. Acceptance of Terms",
                content = "By downloading, installing, accessing, or using RadioLog Pro, you agree to be bound by these Terms and Conditions. If you disagree with any portion of these terms, you must not use or access the Application."
            )

            PolicySection(
                title = "2. Amateur Radio Regulations and Compliance",
                content = "RadioLog Pro is designed as an operational logging aid for licensed amateur radio operators, shortwave listeners (SWLs), and radio hobbyists. You agree to utilize the Application in compliance with all relevant amateur radio laws, frequency allocations, power restrictions, and licensing rules established by your national telecommunications authority (such as the FCC, IARU, ITU, or regional equivalents). You are solely responsible for ensuring your logged contacts reflect legitimate, authorized amateur transmissions."
            )

            PolicySection(
                title = "3. Local Data Storage & User Responsibility for Backups",
                content = "RadioLog Pro operates on an offline-first architecture, storing all logbook databases locally on your device. We do not maintain remote cloud copies of your QSO records. As such:\\n\\n" +
                        "• You are solely responsible for regularly exporting and backing up your log data (via ADIF or CSV exports).\\n" +
                        "• We assume no liability for any loss, corruption, or inability to recover QSO records resulting from device damage, app uninstallation, storage clearing, or operating system updates."
            )

            PolicySection(
                title = "4. Third-Party Integrations & Data Accuracy",
                content = "RadioLog Pro provides optional integrations with external services, including QRZ.com and DX Cluster servers. While these features facilitate automated lookup and spot monitoring, we make no guarantees regarding the continuous uptime, data accuracy, or completeness of third-party services. RadioLog Pro is not affiliated with or endorsed by QRZ.com."
            )

            PolicySection(
                title = "5. Subscriptions & Refunds",
                content = "Certain features (such as DX Cluster access, advanced stats, or multi-profile management) may require a Pro subscription. All billing transactions are managed by Google Play Billing according to Google's standard terms. Subscription cancellations, renewals, and refund requests must be managed through your Google Play account settings."
            )

            PolicySection(
                title = "6. Customer Support Policy and Communications",
                content = "RadioLog Pro provides a built-in \\"Contact Support\\" system to assist users with technical issues, feedback, and feature suggestions:\\n\\n" +
                        "• Support Scope: Support is provided for troubleshooting application malfunctions, explaining logging workflows, investigating bug reports, and receiving user feedback. Support does not guarantee custom software development or specialized hardware integration.\\n\\n" +
                        "• Response Times: We make reasonable commercial efforts to respond to support inquiries within 12 to 48 hours following submission. Response times may vary depending on ticket volume, weekends, holidays, and inquiry complexity.\\n\\n" +
                        "• User Conduct: You agree to engage with our support team courteously. You may not submit messages that are abusive, defamatory, harassing, obscene, sexually explicit, fraudulent, spam, or intended to disrupt support operations. We reserve the right to decline assistance to anyone engaging in abusive behavior.\\n\\n" +
                        "• Technical Diagnostic Data: When submitting a message through the in-app support system, non-sensitive diagnostic metadata (such as app version number and Android OS version) may be included to assist our technical team in reproducing and resolving reported issues."
            )

            PolicySection(
                title = "7. Intellectual Property & Prohibited Uses",
                content = "RadioLog Pro, including its source code, user interface design, assets, branding, and documentation, is the proprietary property of the developer and is protected under intellectual property laws. You agree not to reverse engineer, decompile, duplicate, modify, distribute, or create derivative works from any portion of the Application without prior written authorization."
            )

            PolicySection(
                title = "8. Disclaimer of Warranties",
                content = "RadioLog Pro is provided on an \\"AS IS\\" and \\"AS AVAILABLE\\" basis without warranties of any kind, either express or implied, including but not limited to warranties of merchantability, fitness for a particular radio logging purpose, or non-infringement."
            )

            PolicySection(
                title = "9. Limitation of Liability",
                content = "To the maximum extent permitted by law, the developer shall not be liable for any direct, indirect, incidental, special, or consequential damages resulting from your use of or inability to use the Application or any data loss."
            )

            PolicySection(
                title = "10. Modifications to Terms",
                content = "We reserve the right to modify these Terms and Conditions at any time. Continued use of RadioLog Pro after changes are posted constitutes your acceptance of the revised terms."
            )

            PolicySection(
                title = "11. Contact Information & Support Channel",
                content = "If you have questions regarding these Terms and Conditions, or need support assistance, please reach out to us:\\n\\n" +
                        "• In-App Support: Settings → Contact Support\\n" +
                        "• Direct Support Email: radiologpro.support@gmail.com"
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
"""

with open("app/src/main/java/com/example/ui/screens/TermsAndConditionsScreen.kt", "w") as f:
    f.write(content)
