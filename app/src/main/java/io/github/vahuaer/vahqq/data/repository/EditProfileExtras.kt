package io.github.vahuaer.vahqq.data.repository

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 「编辑资料」里那两项没有桥接能力的字段（生日 / 地区）的本地存储。
 *
 * 为什么是本地：`UserProfile` 目前只承载昵称/签名/头像，QQ Kernel 也没暴露「读自己的生日/地区」的接口；
 * 直接往宿主写又需要服务端的资料编辑链路（`FriendProfileMoreInfoActivity` 自带保存上传）。
 * 所以这里先做成**本机生效**的本地字段，存 prefs，改动即时反映到编辑资料页。
 * 以后若接了内核读写，只需在这里换成远端来源，界面不用动。
 */
object EditProfileExtras {

    private const val PREFS = "modernqq_edit_profile"
    private const val KEY_BIRTHDAY = "birthday"
    private const val KEY_REGION = "region"

    data class Snapshot(
        val birthday: String = "",
        val region: String = "",
    )

    private val _flow = MutableStateFlow(Snapshot())
    val flow: StateFlow<Snapshot> = _flow.asStateFlow()

    @Volatile
    private var loaded = false

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun ensureLoaded(context: Context) {
        if (loaded) return
        val p = prefs(context)
        _flow.value = Snapshot(
            birthday = p.getString(KEY_BIRTHDAY, "").orEmpty(),
            region = p.getString(KEY_REGION, "").orEmpty(),
        )
        loaded = true
    }

    fun saveBirthday(context: Context, value: String) {
        prefs(context).edit().putString(KEY_BIRTHDAY, value).apply()
        _flow.value = _flow.value.copy(birthday = value)
        loaded = true
    }

    fun saveRegion(context: Context, value: String) {
        prefs(context).edit().putString(KEY_REGION, value).apply()
        _flow.value = _flow.value.copy(region = value)
        loaded = true
    }
}
