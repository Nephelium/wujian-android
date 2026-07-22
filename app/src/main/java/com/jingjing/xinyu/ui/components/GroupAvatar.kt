package com.jingjing.xinyu.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jingjing.xinyu.R
import com.jingjing.xinyu.domain.chat.AgentProfile
import com.jingjing.xinyu.domain.chat.PRIMARY_AGENT_ID
import kotlin.math.ceil
import kotlin.math.sqrt

@Composable
fun GroupAvatar(
    members: List<AgentProfile>,
    contentDescription: String,
    modifier: Modifier = Modifier,
    userName: String = "我",
    userAvatarPath: String = "",
) {
    val visible = buildList {
        add(GroupAvatarItem(userAvatarPath, userName.ifBlank { "我" }))
        members.forEach { member ->
            add(
                GroupAvatarItem(
                    imagePath = member.avatarPath,
                    fallbackText = member.name,
                    fallbackDrawable = if (member.id == PRIMARY_AGENT_ID) R.drawable.avatar_qiuye else null,
                ),
            )
        }
    }.take(9)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(3.dp)) {
            val columns = ceil(sqrt(visible.size.coerceAtLeast(1).toDouble())).toInt()
            val rows = ceil(visible.size.coerceAtLeast(1).toDouble() / columns).toInt()
            val spacing = 2.dp
            val cellSize = (maxWidth - spacing * (columns - 1)) / columns
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterVertically)) {
                repeat(rows) { rowIndex ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterHorizontally)) {
                        val rowMembers = visible.drop(rowIndex * columns).take(columns)
                        rowMembers.forEach { member ->
                            ProfileAvatar(
                                imagePath = member.imagePath,
                                fallbackText = member.fallbackText,
                                contentDescription = contentDescription,
                                modifier = Modifier.size(cellSize),
                                fallbackDrawable = member.fallbackDrawable,
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class GroupAvatarItem(
    val imagePath: String,
    val fallbackText: String,
    val fallbackDrawable: Int? = null,
)
