package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.model.TransactionCategory

// Brand & Editorial Ledger Palette
val ForestEmerald = Color(0xFF0C563F)
val BrightEmerald = Color(0xFF059669)
val SoftMint = Color(0xFFD1FAE5)
val DeepMintInk = Color(0xFF064E3B)

val WarmCoral = Color(0xFFE11D48)
val SoftCoral = Color(0xFFFFE4E6)
val DeepCoralInk = Color(0xFF881337)

val WarmAmber = Color(0xFFD97706)
val SoftAmber = Color(0xFFFEF3C7)

val SlateInk = Color(0xFF0F172A)
val MutedSlate = Color(0xFF64748B)
val PaperCanvas = Color(0xFFF6F7F9)
val CardWhite = Color(0xFFFFFFFF)
val SoftSurfaceVariant = Color(0xFFEDF1F4)
val HairlineBorderLight = Color(0xFFE2E8F0)

// Dark Theme Palette
val DarkCanvas = Color(0xFF0B1215)
val DarkCard = Color(0xFF131E23)
val DarkSurfaceVariant = Color(0xFF1C2B32)
val DarkBorder = Color(0xFF253740)
val DarkTextPrimary = Color(0xFFF1F5F9)
val DarkTextSecondary = Color(0xFF94A3B8)
val DarkEmerald = Color(0xFF34D399)
val DarkEmeraldContainer = Color(0xFF064E3B)
val DarkCoral = Color(0xFFFB7185)
val DarkCoralContainer = Color(0xFF4C0519)
val DarkAmber = Color(0xFFFBBF24)
val DarkAmberContainer = Color(0xFF451A03)

fun categoryColor(category: TransactionCategory): Color = when (category) {
    TransactionCategory.FOOD -> Color(0xFFEA580C)
    TransactionCategory.TRANSPORT -> Color(0xFF0284C7)
    TransactionCategory.RENT_BILLS -> Color(0xFF7C3AED)
    TransactionCategory.SHOPPING -> Color(0xFFDB2777)
    TransactionCategory.HEALTH -> Color(0xFF0D9488)
    TransactionCategory.SALARY_FREELANCE -> Color(0xFF059669)
    TransactionCategory.SALES -> Color(0xFF10B981)
    TransactionCategory.INVENTORY -> Color(0xFFD97706)
    TransactionCategory.BUSINESS_EXPENSE -> Color(0xFF6366F1)
    TransactionCategory.SAVINGS -> Color(0xFF2563EB)
    TransactionCategory.OTHER -> Color(0xFF64748B)
}
