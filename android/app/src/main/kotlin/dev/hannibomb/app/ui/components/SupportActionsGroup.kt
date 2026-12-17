package dev.hannibomb.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.hannibomb.app.R
import dev.hannibomb.app.ui.theme.GoogleSansRounded

const val GITHUB_REPO_URL = "https://github.com/hanni_phmm/hannibomb"

private val RepositoryRowShape = itemShapeFor(0, 1)
private val BadgeShape = RoundedCornerShape(14.dp)

@Composable
fun SupportActionsGroup(
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        SupportActionRow(
            title = stringResource(R.string.about_star_title),
            subtitle = stringResource(R.string.about_star_sub),
            shape = RepositoryRowShape,
            badgeShape = BadgeShape,
            badgeColor = MaterialTheme.colorScheme.primaryContainer,
            onClick = { onOpenUrl(GITHUB_REPO_URL) },
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_github),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
fun SupportActionRow(
    title: String,
    subtitle: String,
    shape: RoundedCornerShape,
    badgeShape: Shape,
    badgeColor: Color,
    onClick: () -> Unit,
    badgeIcon: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = monetCardColor(tintRatio = 0.18f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .size(48.dp)
                        .background(badgeColor, badgeShape),
            ) {
                badgeIcon()
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = GoogleSansRounded,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
