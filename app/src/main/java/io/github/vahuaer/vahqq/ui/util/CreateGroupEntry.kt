package io.github.vahuaer.vahqq.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.vahuaer.vahqq.data.source.AppDataSources
import io.github.vahuaer.vahqq.ui.navigation3.LocalNavigator
import io.github.vahuaer.vahqq.ui.navigation3.Route

/**
 * 「创建群聊」的统一入口 —— 消息页右上角加号菜单与「群聊」页汇总卡共用这一份逻辑：
 *
 * 1. 先试宿主的原生建群页 `HostPageSource.openNativeCreateGroup()`
 *    （`QRoute.api(ITroopCreatePage).launchCreatePage(activity)`，QQ 自己会补齐服务端下发的建群配置）；
 * 2. 拉不起来（独立 App 形态 / 宿主 API 缺失 / 调用抛异常）再回退到我们自己的选人页 [Route.CreateGroup]。
 *
 * 两份入口以前各写一遍，容易只改一处；现在只留这里。
 */
@Composable
fun rememberCreateGroupEntry(): () -> Unit {
    val navigator = LocalNavigator.current
    return remember(navigator) {
        {
            val launched = AppDataSources.hostPageSource?.openNativeCreateGroup() == true
            if (!launched) navigator.push(Route.CreateGroup)
        }
    }
}
