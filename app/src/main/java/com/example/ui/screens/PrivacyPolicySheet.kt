package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.ui.components.tapMotion
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.ui.components.ResourceImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.i18n.AppStrings
import com.example.model.AppLanguage
import com.example.ui.theme.LocalLedgerColors

private data class PolicySection(
    val icon: ImageVector,
    val title: String,
    val body: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicySheet(
    language: AppLanguage,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onCopiedFeedback: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val extended = LocalLedgerColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val sections = if (language == AppLanguage.BN) {
        listOf(
            PolicySection(
                icon = Icons.Outlined.PersonOutline,
                title = "১. আমরা যে তথ্য সংগ্রহ করি",
                body = "গুগল অথবা ইমেইল ও পাসওয়ার্ড দিয়ে সাইন-ইন করলে Firebase Authentication আপনার অ্যাকাউন্ট ও ইউনিক আইডি (UID) পরিচালনা করে; আপনার প্রোফাইল এবং আপনার নিজে যোগ করা আয়-ব্যয়, বাকি লেনদেন, ভাষা ও মুদ্রা সেটিংস সংরক্ষিত হয়। বিজ্ঞাপন প্রদর্শনের জন্য Google AdMob ডিভাইসের Advertising ID এবং সাধারণ ডিভাইস/ডায়াগনস্টিক তথ্য সংগ্রহ করতে পারে।"
            ),
            PolicySection(
                icon = Icons.Outlined.Storage,
                title = "২. তথ্যের ব্যবহার",
                body = "এই তথ্য শুধুমাত্র আপনার ব্যক্তিগত হিসাব সংরক্ষণ, ডিভাইসজুড়ে ক্লাউড সিঙ্ক, ব্যাকআপ/রিস্টোর, PNG স্টেটমেন্ট এক্সপোর্ট এবং আপনার নির্দেশিত শেয়ার বা রেফারেল মেসেজ তৈরির কাজে ব্যবহৃত হয়।"
            ),
            PolicySection(
                icon = Icons.Outlined.Lock,
                title = "৩. নিরাপত্তা ও এনক্রিপশন",
                body = "সকল ডেটা এনক্রিপ্টেড সংযোগে (TLS) Google Firebase-এ সংরক্ষিত হয় এবং সিকিউরিটি রুলসের মাধ্যমে অন্য কেউ আপনার হিসাব দেখতে বা পরিবর্তন করতে পারে না। ব্যাকআপ ও এক্সপোর্ট Android সিস্টেম ফাইল পিকার দিয়ে হয়—কোনো অতিরিক্ত স্টোরেজ পারমিশন নেওয়া হয় না।"
            ),
            PolicySection(
                icon = Icons.Outlined.Shield,
                title = "৪. তৃতীয় পক্ষের সাথে ডেটা শেয়ার ও বিজ্ঞাপন",
                body = "হিসাবখাতা আপনার ব্যক্তিগত হিসাব বা আর্থিক লেনদেনের তথ্য কখনো বিক্রি করে না এবং বিজ্ঞাপনদাতাদের সাথে শেয়ার করে না। অ্যাকাউন্ট সিঙ্কের জন্য Google Firebase এবং ব্যানার বিজ্ঞাপন দেখানোর জন্য Google Mobile Ads (AdMob) ব্যবহৃত হয়।"
            ),
            PolicySection(
                icon = Icons.Outlined.DeleteSweep,
                title = "৫. আপনার নিয়ন্ত্রণ ও ডেটা মুছে ফেলা",
                body = "সেটিংস থেকে যেকোনো সময় আপনি JSON ব্যাকআপ বা PNG স্টেটমেন্ট নিতে পারেন, সব লেনদেন মুছতে পারেন অথবা পরিচয় যাচাই করে Firebase অ্যাকাউন্ট ও ক্লাউডের সব হিসাব স্থায়ীভাবে মুছে ফেলতে পারেন। আগে এক্সপোর্ট করা ফাইল স্বয়ংক্রিয়ভাবে মুছবে না।"
            ),
            PolicySection(
                icon = Icons.Outlined.ChildCare,
                title = "৬. শিশুদের প্রাইভেসি",
                body = "এই অ্যাপটি ১৩ বছরের কম বয়সী শিশুদের জন্য তৈরি নয় এবং আমরা জেনেশুনে তাদের কাছ থেকে কোনো ব্যক্তিগত তথ্য সংগ্রহ করি না।"
            ),
            PolicySection(
                icon = Icons.Outlined.SupportAgent,
                title = "৭. যোগাযোগ ও নীতিমালার পরিবর্তন",
                body = "প্রাইভেসি সম্পর্কিত যেকোনো প্রশ্ন বা অনুরোধের জন্য Google Play লিস্টিংয়ের ডেভেলপার সাপোর্ট ইমেইলে যোগাযোগ করুন। ভবিষ্যতে কোনো গুরুত্বপূর্ণ পরিবর্তন হলে অ্যাপের এই পেজেই তা হালনাগাদ করা হবে।"
            )
        )
    } else {
        listOf(
            PolicySection(
                icon = Icons.Outlined.PersonOutline,
                title = "1. Information We Collect",
                body = "When you sign in with Google or email/password, Firebase Authentication manages your sign-in identity and UID; the app stores your profile along with the transactions, loans/due ledger entries, language, and currency preferences you choose to enter. Theme, budget target, privacy mask, and any applied referral code remain stored locally on your device. To serve ads, Google Mobile Ads (AdMob) may collect device Advertising ID and basic diagnostic data."
            ),
            PolicySection(
                icon = Icons.Outlined.Storage,
                title = "2. How We Use Your Information",
                body = "Your data is used strictly to provide personal accounting, category breakdowns, cashflow insights, real-time cloud sync across your devices, manual JSON backup/restore, PNG statement export, and share messages that you explicitly trigger."
            ),
            PolicySection(
                icon = Icons.Outlined.Lock,
                title = "3. Security & Encryption",
                body = "All cloud traffic is encrypted in transit (TLS). Firestore security rules strictly isolate each user's records so no other account can read or modify your ledger. Backups and PNG exports use Android's zero-permission system file picker, and sensitive local session caches are excluded from device auto-backup."
            ),
            PolicySection(
                icon = Icons.Outlined.Shield,
                title = "4. Data Sharing, Third Parties & Ads",
                body = "HisabKhata does not sell, rent, or trade your personal or financial ledger data, and never shares your income, expense, or contact records with advertisers. Google Firebase Authentication and Cloud Firestore are used to sync your account, and Google Mobile Ads (AdMob) is used to display banner ads."
            ),
            PolicySection(
                icon = Icons.Outlined.DeleteSweep,
                title = "5. Your Rights & Data Deletion",
                body = "You have full control over your data. From Settings, you can export your records (JSON or PNG statement), clear all transactions and ledger entries, or request permanent deletion of your Firebase sign-in account, cloud profile and stored ledger records after identity verification. Exported files are not deleted automatically."
            ),
            PolicySection(
                icon = Icons.Outlined.ChildCare,
                title = "6. Children's Privacy",
                body = "HisabKhata is not directed to children under the age of 13, and we do not knowingly collect personal information from children."
            ),
            PolicySection(
                icon = Icons.Outlined.SupportAgent,
                title = "7. Contact & Policy Updates",
                body = "For any privacy questions or deletion inquiries, contact the developer through the support email listed on the Google Play store page. Material updates to this policy will be reflected directly in this section."
            )
        )
    }

    val fullPolicyPlainText = buildString {
        append("${strings.appTitle} — ${strings.privacyPolicyTitle}\n")
        append("${strings.privacyLastUpdated}\n")
        append("Package: ${BuildConfig.APPLICATION_ID} • v${BuildConfig.VERSION_NAME}\n\n")
        sections.forEach { sec ->
            append("${sec.title}\n${sec.body}\n\n")
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ResourceImage(
                    id = R.drawable.ic_hisabkhata_logo,
                    contentDescription = strings.appTitle,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(38.dp)
                )
                Column {
                    Text(
                        text = strings.privacyPolicyTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${strings.privacyLastUpdated} • v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            sections.forEach { section ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, extended.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = section.icon,
                                contentDescription = section.title,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = section.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(ClipData.newPlainText(strings.privacyPolicyTitle, fullPolicyPlainText))
                        onCopiedFeedback(strings.policyCopied)
                    },
                    modifier = Modifier.tapMotion()
                        .weight(1f)
                        .testTag("copy_privacy_policy_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = strings.copyPolicyText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(strings.copyPolicyText, maxLines = 1)
                }
                Button(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "${strings.appTitle} — ${strings.privacyPolicyTitle}")
                            putExtra(Intent.EXTRA_TEXT, fullPolicyPlainText)
                        }
                        context.startActivity(Intent.createChooser(intent, strings.privacyPolicyTitle))
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.tapMotion()
                        .weight(1f)
                        .testTag("share_privacy_policy_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = strings.sharePolicyText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(strings.sharePolicyText, maxLines = 1)
                }
            }
        }
    }
}
