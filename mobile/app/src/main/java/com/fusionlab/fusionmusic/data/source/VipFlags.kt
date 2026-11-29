package com.fusionlab.fusionmusic.data.source

import com.fusionlab.fusionmusic.data.net.int
import com.fusionlab.fusionmusic.data.net.obj
import com.fusionlab.fusionmusic.data.net.string
import kotlinx.serialization.json.JsonObject

/**
 * 各音源「VIP / 付费」标记的归一化判定。
 *
 * 只服务界面角标，不参与取播放地址 —— 能不能放仍由 [BaseMusicSource.getMusicUrl]
 * 的返回值决定。映射与桌面端 `app/sources` 里的 `vip_from_*` 保持同一份口径，
 * 改一处必须同步另一处（README「VIP 标记」有对照表）。
 *
 * 为什么不用统一的 `fee` 字段：六家音源的权限字段名和取值完全不同，硬塞进
 * MusicInfo.fee 会让「翻唱排序」等既有逻辑跟着漂。这里只收敛成一个布尔。
 */
internal object VipFlags {
    /**
     * 网易云 `privilege.fee`：**只有 1（会员专享）算 VIP**。
     *
     * 4 是数字专辑（要单独购买），8 是「低音质免费」——普通用户仍能听
     * 128K/320K，只是无损/母带要会员。把 4/8 也算进来会让一张普通歌单
     * 几乎全飘「VIP」角标，官方客户端并不会这样标。
     */
    fun netease(fee: Int): Boolean = fee == 1

    /**
     * QQ 音乐 `pay`：payplay=1 会员才能播，payalbum>0 数字专辑。
     * paytrackprice 几乎每首热门歌都有（单曲购买入口），不能当标记用。
     */
    fun qq(pay: JsonObject?): Boolean =
        (pay?.int("payplay") ?: 0) == 1 || (pay?.int("payalbum") ?: 0) > 0

    /** 酷狗：会员与数字专辑都是 PayType=3 / Privilege=10，免费歌是 0/0。 */
    fun kugou(item: JsonObject): Boolean =
        item.int("PayType") == 3 || item.int("Privilege") == 10

    /**
     * 酷我 `payInfo.paytype`：2/3 = 会员或数字专辑；0 = 免费
     * （feeType.vip=1 但 paytype=0 只代表高音质要会员，不算「要会员才能听」）。
     */
    fun kuwo(item: JsonObject): Boolean {
        val paytype = item.obj("payInfo")?.int("paytype") ?: 0
        return paytype == 2 || paytype == 3
    }

    /** 咪咕：会员与数字专辑都是 vipType=1 / chargeAuditions=1。 */
    fun migu(item: JsonObject): Boolean =
        item.string("vipType") == "1" || item.string("chargeAuditions") == "1"
}
