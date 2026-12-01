package com.poopdiary.app.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.poopdiary.app.data.AppState
import com.poopdiary.app.data.bristolOf
import com.poopdiary.app.ui.screens.FoodScreen
import com.poopdiary.app.ui.screens.HomeScreen
import com.poopdiary.app.ui.screens.InsightScreen
import com.poopdiary.app.ui.screens.LogScreen

private val TABS = listOf("首页", "记录", "饮食", "趋势")

@Composable
fun RootScreen(state: AppState) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val ctx = LocalContext.current

    Scaffold(
        containerColor = Cream,
        bottomBar = {
            AppBottomBar(selected = tab, onSelect = { tab = it })
        }
    ) { inner ->
        Box(
            Modifier
                .padding(inner)
                .fillMaxSize()
        ) {
            when (tab) {
                0 -> HomeScreen(
                    state = state,
                    onAdd = { tab = 1 },
                    onSeeAll = { tab = 3 }
                )

                1 -> LogScreen(
                    state = state,
                    onSaved = { level ->
                        val b = bristolOf(level)
                        Toast.makeText(ctx, "已记录 ${level} 型 · ${b.title}", Toast.LENGTH_SHORT).show()
                        tab = 0
                    }
                )

                2 -> FoodScreen(state = state)

                else -> InsightScreen(state = state)
            }
        }
    }
}

@Composable
private fun AppBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    Surface(
        color = CardBg,
        border = BorderStroke(1.dp, Line.copy(alpha = 0.8f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            TABS.forEachIndexed { index, label ->
                val active = index == selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (active) Color(0xFFFBEEDD) else Color.Transparent)
                        .clickable { onSelect(index) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NavIcon(kind = index, tint = if (active) BrownDeep else Ink3)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = label,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (active) BrownDeep else Ink3
                    )
                }
            }
        }
    }
}