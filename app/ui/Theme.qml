pragma Singleton
import QtQuick
import FluentUI

/*!
    全局视觉令牌。

    颜色体系：以「星云紫」为品牌主色，配合中性灰阶构成克制、耐看的暗/亮两套表面，
    避免纯黑与纯白带来的廉价感。所有派生色都从 `accent` 计算，用户在设置里换主色时
    整套 UI 会同步变化。
*/
QtObject {
    id: theme

    // ── 品牌色 ──────────────────────────────────────────
    property color accent: "#6C4DF6"
    readonly property color accentGradientEnd: "#A855F7"
    readonly property color accentHover: Qt.lighter(accent, 1.15)
    readonly property color accentPressed: Qt.darker(accent, 1.15)
    readonly property color accentSoft: theme.dark
        ? Qt.rgba(accent.r, accent.g, accent.b, 0.20)
        : Qt.rgba(accent.r, accent.g, accent.b, 0.10)
    // 注意：不能命名为 onAccent —— QML 会把它当成 accent 信号的处理器
    readonly property color accentText: "#FFFFFF"

    // ── 表面 ────────────────────────────────────────────
    readonly property bool dark: FluTheme.dark

    /*! 分区不透明度（0.0-1.0）。默认 1 = 实色。
     *
     * 启用自定义背景图时由 AppBackground 按设置里的**分区**参数改写：
     * 内容区（主体）没有面板色，图直接透出来最清；侧边栏 / 播放栏 / 覆盖层 /
     * 卡片各自压一层，越"贴边"越实 —— 层次一眼能看出来，又不至于把图全挡掉。
     */
    property real alphaSidebar: 1.0
    property real alphaBottom: 1.0
    property real alphaOverlay: 1.0
    property real alphaCard: 1.0

    function _surface(color, alpha) {
        return alpha >= 1.0 ? color : Qt.rgba(color.r, color.g, color.b, alpha)
    }

    readonly property color windowBg: dark ? "#131218" : "#F4F4FA"
    readonly property color navBg: _surface(dark ? "#191821" : "#EDEDF6", alphaSidebar)
    readonly property color cardBg: _surface(dark ? "#1E1D27" : "#FFFFFF", alphaCard)
    readonly property color cardHover: _surface(dark ? "#272633" : "#F4F3FB", alphaCard)
    readonly property color barBg: _surface(dark ? "#1A1923" : "#FFFFFF", alphaBottom)
    readonly property color border: dark ? "#2C2B38" : "#E5E4EF"
    readonly property color divider: dark ? "#262531" : "#EEEDF5"
    readonly property color overlayBg: _surface(dark ? "#16151E" : "#FFFFFF", alphaCard)
    readonly property color scrim: Qt.rgba(0, 0, 0, dark ? 0.55 : 0.28)

    /*! 「浅色块」：标签 / chip / 导航图标底这类**比卡片再深一点**的小块。

    原先这段三元表达式在五个文件里抄了八遍，而且深色值已经漂成四种写法
    （#252431 / #2A2836 / #2C2A38 / #2A2833）—— 同一种角色在不同页面深浅不一，
    看上去像渲染差异。统一到这里。
    */
    readonly property color chipBg: dark ? "#252431" : "#F0EFF7"
    //: 很淡的图标（空态插图、无封面占位上的音符），再淡就看不见了
    readonly property color faintIcon: dark ? "#3A3846" : "#CFCCE0"

    // ── 文本 ────────────────────────────────────────────
    readonly property color textPrimary: FluTheme.fontPrimaryColor
    readonly property color textSecondary: FluTheme.fontSecondaryColor
    readonly property color textTertiary: FluTheme.fontTertiaryColor

    // ── 状态色 ──────────────────────────────────────────
    readonly property color success: dark ? "#3DD68C" : "#16A34A"
    readonly property color warning: dark ? "#FBBF24" : "#D97706"
    readonly property color danger: dark ? "#F87171" : "#DC2626"

    // ── 会员标记 ────────────────────────────────────────
    // 「VIP」是**内容角标**（歌本身要会员），不是交互强调色，所以固定金色、
    // 不跟主色走，才能和音质 / 音源角标一眼分开。浅色主题用深金，
    // 是为了守住 9px 小字的对比度（#D97706 压在浅底上不够黑）。
    readonly property color vipGold: dark ? "#FFC857" : "#8A5A00"
    readonly property color vipSoft: Qt.rgba(
        vipGold.r, vipGold.g, vipGold.b, dark ? 0.18 : 0.10)
    readonly property color vipBorder: Qt.rgba(
        vipGold.r, vipGold.g, vipGold.b, dark ? 0.42 : 0.28)

    // ── 尺寸 ────────────────────────────────────────────
    readonly property int radiusSmall: 6
    readonly property int radius: 10
    readonly property int radiusLarge: 16
    readonly property int titleBarHeight: 34
    readonly property int navWidth: 218
    readonly property int navCompactWidth: 66
    readonly property int playerBarHeight: 94

    // ── 动效 ────────────────────────────────────────────
    property bool animations: true
    readonly property int durationFast: animations ? 110 : 0
    readonly property int durationNormal: animations ? 190 : 0
    readonly property int durationSlow: animations ? 300 : 0

    function mix(a, b, t) {
        return Qt.rgba(a.r + (b.r - a.r) * t,
                       a.g + (b.g - a.g) * t,
                       a.b + (b.b - a.b) * t,
                       a.a + (b.a - a.a) * t)
    }
}
