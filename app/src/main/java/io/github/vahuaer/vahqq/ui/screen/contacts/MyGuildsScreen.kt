package io.github.vahuaer.vahqq.ui.screen.contacts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.vahuaer.vahqq.R
import io.github.vahuaer.vahqq.data.model.GuildItem
import io.github.vahuaer.vahqq.data.source.AppDataSources
import io.github.vahuaer.vahqq.ui.LocalUiMode
import io.github.vahuaer.vahqq.ui.UiMode
import io.github.vahuaer.vahqq.ui.component.ChatAvatar
import io.github.vahuaer.vahqq.ui.component.material.ExpressiveScaffold
import io.github.vahuaer.vahqq.ui.component.material.TonalCard
import io.github.vahuaer.vahqq.ui.component.material.TopBarBackButton
import io.github.vahuaer.vahqq.ui.component.material.expressiveTopAppBarColors
import io.github.vahuaer.vahqq.ui.component.miuix.glass.LocalPageBackdrop
import io.github.vahuaer.vahqq.ui.component.miuix.glass.rememberPageBackdrop
import io.github.vahuaer.vahqq.ui.component.miuix.hyper.CardItem
import io.github.vahuaer.vahqq.ui.component.miuix.hyper.HyperTopAppBar
import io.github.vahuaer.vahqq.ui.component.miuix.hyper.HyperTopBarGlassButton
import io.github.vahuaer.vahqq.ui.component.miuix.hyper.groupedCardItems
import io.github.vahuaer.vahqq.ui.navigation3.LocalNavigator
import io.github.vahuaer.vahqq.ui.theme.LocalEnableBlur
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * 「我加入的频道」列表页。
 *
 * 数据来自宿主 `IGPSService.getGuildList()`（见 `QqBridge.loadJoinedGuilds()`），
 * 点某一行进原生频道会话（`QqBridge.openNativeGuild(guildId)`）。
 */
@Composable
fun MyGuildsScreen() {
    val navigator = LocalNavigator.current
    val onBack: () -> Unit = { navigator.pop() }
    var guilds by remember { mutableStateOf<List<GuildItem>?>(null) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        // 头像要下载到本地缓存（阻塞 IO），不能放在主线程。
        guilds = withContext(Dispatchers.IO) {
            // 独立 App（没有注入 QQ）时没有真实频道，用示例数据填充，避免示例页面点进来是空的。
            AppDataSources.hostPageSource?.loadJoinedGuilds() ?: sampleGuilds
        }
        loading = false
    }

    val context = LocalContext.current
    val openFailed = stringResource(R.string.guild_open_failed)
    val onGuildClick: (GuildItem) -> Unit = { guild ->
        val opened = AppDataSources.hostPageSource?.openNativeGuild(guild.id) == true
        if (!opened) {
            android.widget.Toast.makeText(context, openFailed, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    when (LocalUiMode.current) {
        UiMode.Material -> MyGuildsMaterial(
            guilds = guilds,
            loading = loading,
            onBack = onBack,
            onGuildClick = onGuildClick,
        )

        UiMode.Miuix -> MyGuildsMiuix(
            guilds = guilds,
            loading = loading,
            onBack = onBack,
            onGuildClick = onGuildClick,
        )
    }
}

@Composable
private fun MyGuildsMaterial(
    guilds: List<GuildItem>?,
    loading: Boolean,
    onBack: () -> Unit,
    onGuildClick: (GuildItem) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    ExpressiveScaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.guild_title)) },
                navigationIcon = {
                    TopBarBackButton(
                        onClick = onBack,
                        contentDescription = stringResource(R.string.back),
                    )
                },
                colors = expressiveTopAppBarColors(),
                windowInsets = WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        ),
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(4.dp))
            if (loading) {
                EmptyHintMaterial(stringResource(R.string.guild_loading))
            } else if (guilds.isNullOrEmpty()) {
                EmptyHintMaterial(stringResource(R.string.guild_empty))
            } else {
                guilds.forEach { guild ->
                    TonalCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onGuildClick(guild) },
                    ) {
                        GuildRow(
                            guild = guild,
                            titleStyle = MaterialTheme.typography.titleMedium,
                            subtitleColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(
                Modifier.height(
                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 8.dp
                )
            )
        }
    }
}

@Composable
private fun EmptyHintMaterial(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MyGuildsMiuix(
    guilds: List<GuildItem>?,
    loading: Boolean,
    onBack: () -> Unit,
    onGuildClick: (GuildItem) -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val listState = rememberLazyListState()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberPageBackdrop(enableBlur)

    CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
        Scaffold(
            topBar = {
                HyperTopAppBar(
                    title = stringResource(R.string.guild_title),
                    isContentScrolled = listState.canScrollBackward,
                    backdrop = backdrop,
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        HyperTopBarGlassButton(onClick = onBack) {
                            Icon(
                                imageVector = MiuixIcons.Back,
                                contentDescription = stringResource(R.string.back),
                                tint = colorScheme.onSurface,
                            )
                        }
                    },
                )
            },
            popupHost = { },
            contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Horizontal),
        ) { innerPadding ->
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxHeight()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .then(
                        if (backdrop != null) {
                            Modifier
                                .layerBackdrop(backdrop)
                                .background(colorScheme.surface)
                        } else {
                            Modifier
                        },
                    ),
                contentPadding = innerPadding,
                overscrollEffect = null,
            ) {
                if (loading || guilds.isNullOrEmpty()) {
                    item(key = "empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(
                                    if (loading) R.string.guild_loading else R.string.guild_empty
                                ),
                                fontSize = 14.sp,
                                color = colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                } else {
                    groupedCardItems(
                        keyPrefix = "guilds",
                        outerTopPadding = 12.dp,
                        outerBottomPadding = 6.dp,
                        items = guilds.map { guild ->
                            CardItem(guild.id) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onGuildClick(guild) }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                ) {
                                    GuildRow(
                                        guild = guild,
                                        titleStyle = null,
                                        subtitleColor = colorScheme.onSurfaceVariantSummary,
                                        titleSize = 15.sp,
                                    )
                                }
                            }
                        },
                    )
                }
                item(key = "bottom") {
                    Spacer(
                        Modifier.height(
                            WindowInsets.navigationBars.asPaddingValues()
                                .calculateBottomPadding() + 6.dp
                        )
                    )
                }
            }
        }
    }
}

/** 行内容：频道头像 + 名称 + 人数。Material / Miuix 共用（标题样式由调用方给）。 */
@Composable
private fun GuildRow(
    guild: GuildItem,
    titleStyle: androidx.compose.ui.text.TextStyle?,
    subtitleColor: androidx.compose.ui.graphics.Color,
    titleSize: androidx.compose.ui.unit.TextUnit? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ChatAvatar(
            name = guild.name,
            seed = (guild.id.hashCode() and 0x7FFFFFFF),
            avatarPath = guild.avatarUrl,
            avatarIcon = "guild",
            size = 44.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (titleStyle != null) {
                Text(
                    text = guild.name,
                    style = titleStyle,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = guild.name,
                    fontSize = titleSize ?: 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    color = colorScheme.onSurface,
                )
            }
            if (guild.memberCount > 0) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.guild_members, guild.memberCount),
                    fontSize = 12.sp,
                    color = subtitleColor,
                )
            }
        }
    }
}

/** 独立 App 下的「我的频道」示例数据。 */
internal val sampleGuilds: List<GuildItem> = listOf(
    GuildItem(id = "sample_guild_1", name = "ModernQQ 官方频道", memberCount = 12800),
    GuildItem(id = "sample_guild_2", name = "Compose 中文社区", memberCount = 6400),
    GuildItem(id = "sample_guild_3", name = "Material 3 设计交流", memberCount = 3200),
    GuildItem(id = "sample_guild_4", name = "Miuix 用户组", memberCount = 860),
)
