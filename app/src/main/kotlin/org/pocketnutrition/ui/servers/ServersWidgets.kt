// SPDX-License-Identifier: MPL-2.0
package org.pocketnutrition.ui.servers

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.pocketnutrition.R
import org.pocketnutrition.core.design.PnColor
import org.pocketnutrition.core.design.PnRadius
import org.pocketnutrition.ui.PnIcon
import org.pocketnutrition.ui.Strings
import org.pocketnutrition.ui.targets.TargetStrings

/**
 * A screen of the Servers sub-menu: a back arrow and the serif title, as Nutriments affichés, then a scrolling
 * column of cards. System back is handled by the app shell (Screen.parent).
 */
@Composable
internal fun ServersSubScreen(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .background(PnColor.SurfacePaper),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.semantics { contentDescription = TargetStrings.active.back }) {
                PnIcon(R.drawable.ic_chevron_right, tint = PnColor.InkDefault, modifier = Modifier.rotate(180f), size = 24.dp)
            }
            Text(
                title,
                color = PnColor.InkDefault,
                fontFamily = FontFamily.Serif,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
        }
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** A white card with the hairline border every card of the app wears (white on paper has no edge without it). */
internal fun Modifier.serversCard(): Modifier {
    val shape = RoundedCornerShape(PnRadius.Default)
    return fillMaxWidth()
        .background(PnColor.SurfaceCard, shape)
        .border(1.dp, PnColor.InkLine, shape)
        .clip(shape)
}

/** The tone of a status chip: green for official or on, amber for custom or needing the vault, cream otherwise. */
internal enum class ChipTone(val background: Color, val foreground: Color) {
    OK(PnColor.StatusOkSoft, PnColor.OnSoftOk),
    WARN(PnColor.StatusWarnSoft, PnColor.OnSoftWarn),
    NEUTRAL(PnColor.SurfaceCream, PnColor.InkSoft),
}

@Composable
internal fun StatusChip(text: String, tone: ChipTone, locked: Boolean = false) {
    Row(
        modifier = Modifier
            .background(tone.background, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (locked) PnIcon(R.drawable.ic_lock, tint = tone.foreground, size = 13.dp)
        Text(text, color = tone.foreground, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun ServerStatusChip(status: ServerStatus) {
    val strings = Strings.active
    when (status) {
        ServerStatus.OFFICIAL -> StatusChip(strings.SERVERS_STATUS_OFFICIAL, ChipTone.OK)
        ServerStatus.CUSTOM -> StatusChip(strings.SERVERS_STATUS_CUSTOM, ChipTone.WARN)
    }
}

/** An icon on a cream disc, at the start of a Servers row and of the Servers card. */
@Composable
internal fun IconDisc(@DrawableRes icon: Int, tint: Color = PnColor.BrandLeafDeep) {
    Box(
        modifier = Modifier.size(40.dp).background(PnColor.SurfaceCream, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        PnIcon(icon, tint = tint, size = 22.dp)
    }
}

/**
 * A card that folds: its title (and [hint] under it) with a chevron; unfolded, a divider and [content]. Folded by
 * default; the state survives rotation.
 */
@Composable
internal fun FoldingCard(
    title: String,
    hint: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(modifier = Modifier.serversCard()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button) { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = PnColor.InkDefault, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                hint?.let { Text(it, color = PnColor.InkSoft, fontSize = 13.sp) }
            }
            PnIcon(if (expanded) R.drawable.ic_expand_less else R.drawable.ic_expand_more, tint = PnColor.InkDefault, size = 24.dp)
        }
        if (expanded) {
            HorizontalDivider(color = PnColor.InkLine, modifier = Modifier.padding(horizontal = 16.dp))
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content,
            )
        }
    }
}

/** "Adresse du serveur", the host in large type, and its status, at the top of a server screen. */
@Composable
internal fun AddressBlock(host: String, status: ServerStatus) {
    Row(verticalAlignment = Alignment.Top) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(Strings.active.SERVERS_ADDRESS_LABEL, color = PnColor.InkSoft, fontSize = 13.sp)
            Text(host, color = PnColor.InkDefault, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        ServerStatusChip(status)
    }
}

/** The small label above a field of "Utiliser un autre serveur". */
@Composable
internal fun FieldLabel(text: String) {
    Text(text, color = PnColor.InkSoft, fontSize = 13.sp)
}

/** "Revenir au serveur officiel": a text button with the undo glyph, under the primary button. */
@Composable
internal fun BackToOfficialButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(PnRadius.Default))
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PnIcon(R.drawable.ic_undo, tint = PnColor.BrandLeaf, size = 18.dp)
        Text(Strings.active.SERVERS_BACK_TO_OFFICIAL, color = PnColor.BrandLeaf, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}
