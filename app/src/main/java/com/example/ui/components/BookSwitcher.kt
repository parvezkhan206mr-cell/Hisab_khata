package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BusinessCenter
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.i18n.AppStrings
import com.example.model.AccountScope

@Composable
fun BookSwitcher(
    active: AccountScope,
    strings: AppStrings,
    enabled: Boolean,
    onSelect: (AccountScope) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "book"
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth().selectableGroup()
            .background(colors.surfaceVariant, RoundedCornerShape(18.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AccountScope.entries.forEach { book ->
            val selected = book == active
            val business = book == AccountScope.BUSINESS
            val ink = if (selected) colors.onPrimary else colors.onSurfaceVariant
            Row(
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) colors.primary else Color.Transparent)
                    .tapMotion(enabled).selectable(
                        selected = selected, enabled = enabled, role = Role.Tab,
                        onClick = { if (!selected) onSelect(book) }
                    )
                    .testTag("${tagPrefix}_${book.name.lowercase()}")
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (business) Icons.Outlined.BusinessCenter else Icons.Outlined.PersonOutline,
                    contentDescription = null, tint = ink, modifier = Modifier.size(20.dp)
                )
                Text(
                    text = if (business) strings.scopeBusiness else strings.scopePersonal,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = ink
                )
            }
        }
    }
}
