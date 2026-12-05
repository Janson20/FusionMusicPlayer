import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import FluentUI
import ".."
import "../components"
import "../ArtistNames.js" as ArtistNames

/*!
    展开播放页：大封面 + 滚动歌词 / 歌曲百科 + 完整控制。

    对应草图中底部播放栏右侧的 ^ 展开态。右侧是一块卡片，顶上两个标签页
    「歌词 / 百科」—— 与网易云客户端的歌曲详情页一致。
*/
Item {
    id: control
    objectName: "nowPlayingPanel"

    // 右侧卡片是否展开。收起时两侧的弹性空白把封面区推到水平正中。
    property bool showLyrics: true

    // 右侧卡片的标签页：0 = 歌词，1 = 百科
    property int tab: 0

    //: 标签页定义（``id`` 与上面的 tab 对应）
    readonly property var tabs: [
        { "id": 0, "name": "歌词" },
        { "id": 1, "name": "百科" }
    ]

    // 封面尺寸按可用高度推导（固定值，避免 ColumnLayout 内的循环依赖）
    readonly property int coverSize: Math.max(180, Math.min(320, control.height * 0.34))

    // 歌词文字对齐：默认居中，可在「设置 → 歌词 → 对齐方式」改为靠左 / 靠右
    readonly property int lyricAlign: {
        switch (settings.lyricAlignment) {
        case "left": return Text.AlignLeft
        case "right": return Text.AlignRight
        default: return Text.AlignHCenter
        }
    }

    // 百科只在「页面真的露出来 + 卡片展开 + 停在百科标签」时才去取数 ——
    // 否则每切一首歌都要白跑一次接口（还要顺带搜一次歌曲、一次专辑）
    readonly property bool wikiActive: control.visible && control.showLyrics && control.tab === 1
    onWikiActiveChanged: wiki.setActive(control.wikiActive)
    Component.onCompleted: wiki.setActive(control.wikiActive)

    signal collapseRequested

    // 点歌手名进歌手页。歌手页在主界面那一层，展开播放页盖在它上面，
    // 所以先收起来再打开，否则打开了个看不见的页面。
    function openArtist(name) {
        if (name === "")
            return
        if (app.expanded)
            app.setExpanded(false)
        artist.openByName(name)
    }

    // 点专辑名进专辑页，同上
    function openAlbum() {
        if (player.album === "")
            return
        if (app.expanded)
            app.setExpanded(false)
        album.openById(player.albumId, player.album)
    }

    OverlayBackdrop {
        anchors.fill: parent
        blockerObjectName: "nowPlayingBlocker"
        scrimObjectName: "nowPlayingBackdrop"
    }

    // 顶部一层品牌色柔光（原来的观感保留）
    Rectangle {
        anchors.fill: parent
        gradient: Gradient {
            orientation: Gradient.Vertical
            GradientStop {
                position: 0.0
                color: Theme.dark
                    ? Qt.rgba(Theme.accent.r, Theme.accent.g, Theme.accent.b, 0.16)
                    : Qt.rgba(Theme.accent.r, Theme.accent.g, Theme.accent.b, 0.08)
            }
            GradientStop { position: 0.55; color: "transparent" }
        }
    }

    // ── 顶部工具条 ──────────────────────────────────────
    RowLayout {
        id: topBar
        anchors {
            top: parent.top
            left: parent.left
            right: parent.right
            margins: 20
        }
        spacing: 8

        FluText {
            Layout.fillWidth: true
            text: player.sourceLabel
            font.pixelSize: 11
            color: Theme.textTertiary
            elide: Text.ElideRight
            Layout.alignment: Qt.AlignVCenter
        }

        // 歌词 / 百科的切换挪进了右侧卡片顶部（与歌曲详情页一致），
        // 这里只留「收起」，卡片整体显示与否由底部控制条上的按钮管。
        FluIconButton {
            objectName: "nowPlayingCollapseButton"
            Layout.preferredWidth: 34
            Layout.preferredHeight: 34
            Layout.alignment: Qt.AlignVCenter
            iconSize: 17
            iconSource: FluentIcons.ChevronDown
            iconColor: Theme.textSecondary
            text: "收起"
            onClicked: control.collapseRequested()
        }
    }

    // ── 主体 ────────────────────────────────────────────
    RowLayout {
        anchors {
            top: topBar.bottom
            topMargin: 8
            left: parent.left
            right: parent.right
            bottom: controls.top
            bottomMargin: 8
            leftMargin: 40
            rightMargin: 40
        }
        spacing: 36

        // 歌词隐藏时用它两侧的弹性空白把封面区推到水平正中
        // （不可见的项不参与布局，所以歌词显示时这两个占位等于不存在）
        Item {
            Layout.fillWidth: true
            visible: !control.showLyrics
        }

        // 左：封面与信息
        ColumnLayout {
            id: leftColumn
            objectName: "nowPlayingCoverColumn"
            Layout.preferredWidth: control.coverSize
            Layout.minimumWidth: 180
            Layout.maximumWidth: 330
            Layout.fillWidth: false
            Layout.fillHeight: true
            spacing: 16

            Item { Layout.fillHeight: true }

            Item {
                Layout.alignment: Qt.AlignHCenter
                Layout.preferredWidth: control.coverSize
                Layout.preferredHeight: control.coverSize

                CoverArt {
                    anchors.fill: parent
                    radiusSize: Theme.radiusLarge
                    source: player.coverUrl
                }

                Rectangle {
                    anchors.fill: parent
                    radius: Theme.radiusLarge
                    color: "transparent"
                    border.width: 1
                    border.color: Theme.dark ? "#33FFFFFF" : "#12000000"
                }

                // 右键存封面（大封面点左键没有别的用途，所以只吃右键）
                MouseArea {
                    objectName: "nowPlayingCoverArea"
                    anchors.fill: parent
                    acceptedButtons: Qt.RightButton
                    cursorShape: Qt.PointingHandCursor
                    onClicked: coverMenu.popup()
                }

                FluMenu {
                    id: coverMenu
                    objectName: "nowPlayingCoverMenu"
                    FluMenuItem {
                        objectName: "nowPlayingSaveCoverItem"
                        text: "保存封面…"
                        enabled: player.currentTrack !== null
                        onClicked: coverSaveDialog.openFor(player.currentTrack)
                    }
                }
            }

            ColumnLayout {
                Layout.fillWidth: true
                spacing: 6

                FluText {
                    Layout.fillWidth: true
                    text: player.title !== "" ? player.title : "未在播放"
                    font.pixelSize: 22
                    font.weight: Font.Bold
                    color: Theme.textPrimary
                    elide: Text.ElideRight
                    horizontalAlignment: Text.AlignHCenter
                }

                // 歌手名可点（进歌手页）。歌手多的时候只铺开前几位，
                // 剩下的收进「等 N 人」（点开是完整列表）——
                // RowLayout 不会换行，十几个歌手会把这一行撑到窗口两边去。
                ArtistLinkRow {
                    Layout.fillWidth: true
                    Layout.preferredHeight: implicitHeight
                    source: ArtistNames.split(player.artist)
                    limit: 2
                    pixelSize: 13
                    normalColor: Theme.textSecondary
                    linkMinWidth: 36
                    linkMaxWidth: 220
                    moreMaxWidth: 220
                    horizontalAlign: Text.AlignHCenter
                    objectPrefix: "nowPlayingArtist"
                    menuObjectName: "nowPlayingArtistMenu"
                    onArtistActivated: function (id, name) { control.openArtist(name) }
                    onArtistChosen: function (name) { control.openArtist(name) }
                }

                // 专辑名可点（进专辑页）
                FluText {
                    objectName: "nowPlayingAlbumLink"
                    Layout.alignment: Qt.AlignHCenter
                    Layout.maximumWidth: 340
                    visible: player.album !== ""
                    text: player.album
                    font.pixelSize: 12
                    font.underline: npAlbumMouse.containsMouse
                    color: npAlbumMouse.containsMouse ? Theme.accent : Theme.textTertiary
                    elide: Text.ElideRight

                    MouseArea {
                        id: npAlbumMouse
                        anchors.fill: parent
                        hoverEnabled: true
                        cursorShape: Qt.PointingHandCursor
                        onClicked: control.openAlbum()
                    }
                }

                RowLayout {
                    Layout.alignment: Qt.AlignHCenter
                    Layout.topMargin: 4
                    spacing: 8

                    // 与旁边 20px 的音质胶囊对齐，不用默认的 16px 小角标
                    VipBadge {
                        visible: player.vip
                        fontSize: 10
                        implicitHeight: 20
                        Layout.alignment: Qt.AlignVCenter
                    }

                    Rectangle {
                        Layout.preferredWidth: qText2.implicitWidth + 16
                        Layout.preferredHeight: 20
                        radius: 10
                        color: Theme.accentSoft
                        FluText {
                            id: qText2
                            anchors.centerIn: parent
                            text: player.qualityLabel
                            font.pixelSize: 10
                            color: Theme.accent
                        }
                    }

                    FluIconButton {
                        Layout.preferredWidth: 30
                        Layout.preferredHeight: 30
                        iconSize: 15
                        iconSource: player.isFavorite ? FluentIcons.HeartFill : FluentIcons.Heart
                        iconColor: player.isFavorite ? Theme.accent : Theme.textSecondary
                        text: player.isFavorite ? "取消喜欢" : "我喜欢"
                        visible: player.title !== ""
                        onClicked: player.toggleFavorite()
                    }
                }
            }

            Item { Layout.fillHeight: true }
        }

        Item {
            Layout.fillWidth: true
            visible: !control.showLyrics
        }

        // 右：歌词 / 百科（顶部两个标签页，与歌曲详情页一致）
        Rectangle {
            id: rightCard
            Layout.fillWidth: true
            Layout.minimumWidth: 260
            Layout.fillHeight: true
            visible: control.showLyrics
            radius: Theme.radiusLarge
            color: Theme.dark ? Qt.rgba(1, 1, 1, 0.03) : Qt.rgba(1, 1, 1, 0.55)
            border.width: 1
            border.color: Theme.border
            clip: true

            // ── 标签栏 ──────────────────────────────────────
            RowLayout {
                id: tabBar
                anchors {
                    top: parent.top
                    left: parent.left
                    right: parent.right
                    margins: 14
                }
                spacing: 8

                Repeater {
                    model: control.tabs
                    delegate: Rectangle {
                        objectName: "nowPlayingTab"
                        required property var modelData

                        implicitWidth: tabLabel.implicitWidth + 26
                        implicitHeight: 28
                        radius: 14
                        color: control.tab === modelData.id
                            ? Theme.accent
                            : (tabMouse.containsMouse ? Theme.accentSoft : (Theme.chipBg))
                        Behavior on color { ColorAnimation { duration: Theme.durationFast } }

                        FluText {
                            id: tabLabel
                            anchors.centerIn: parent
                            text: modelData.name
                            font.pixelSize: 12
                            font.weight: control.tab === modelData.id ? Font.DemiBold : Font.Normal
                            color: control.tab === modelData.id ? Theme.accentText : Theme.textSecondary
                        }

                        MouseArea {
                            id: tabMouse
                            anchors.fill: parent
                            hoverEnabled: true
                            cursorShape: Qt.PointingHandCursor
                            onClicked: control.tab = modelData.id
                        }
                    }
                }

                Item { Layout.fillWidth: true }
            }

            // ── 歌词工具条：来源 / 换一份 / 时间轴校准 ─────────────
            // 单独一行（不塞进标签栏）：右侧卡片最窄只有 260 px，标签 + 五颗
            // 胶囊挤在一行会溢出成一条被截断的横条。
            RowLayout {
                id: lyricToolbar
                objectName: "lyricToolbar"
                anchors {
                    top: tabBar.bottom
                    left: parent.left
                    right: parent.right
                    topMargin: 6
                    leftMargin: 16
                    rightMargin: 14
                }
                spacing: 4
                visible: control.tab === 0

                FluText {
                    text: player.lyricSourceLabel
                    font.pixelSize: 10
                    color: Theme.textTertiary
                    elide: Text.ElideRight
                    Layout.maximumWidth: 96
                    visible: text !== ""
                }

                Item { Layout.fillWidth: true }

                ChipButton {
                    objectName: "lyricSearchChip"
                    text: player.lyricSearching ? "搜索中…" : "换歌词"
                    enabled: !player.lyricSearching
                    onClicked: {
                        player.searchLyricCandidates()
                        lyricCandidatesMenu.popup()
                    }
                }

                ChipButton {
                    objectName: "lyricOffsetMinus"
                    text: "-0.1s"
                    enabled: player.hasLyrics
                    onClicked: player.nudgeLyricOffset(-100)
                }

                FluText {
                    text: (player.lyricOffset > 0 ? "+" : "") + (player.lyricOffset / 1000).toFixed(1) + "s"
                    font.pixelSize: 10
                    color: player.lyricOffset === 0 ? Theme.textTertiary : Theme.accent
                    visible: player.lyricOffset !== 0
                }

                ChipButton {
                    objectName: "lyricOffsetPlus"
                    text: "+0.1s"
                    enabled: player.hasLyrics
                    onClicked: player.nudgeLyricOffset(100)
                }

                ChipButton {
                    objectName: "lyricOverrideReset"
                    text: "恢复"
                    active: player.lyricOverridden
                    visible: player.lyricOverridden
                    onClicked: player.clearLyricOverride()
                }

                FluMenu {
                    id: lyricCandidatesMenu
                    objectName: "lyricCandidatesMenu"
                    width: 260

                    FluMenuItem {
                        text: player.lyricSearching ? "正在搜索其它音源…" : "没有找到其它音源的歌词"
                        enabled: false
                        visible: player.lyricSearching || player.lyricCandidates.length === 0
                    }

                    Repeater {
                        model: player.lyricCandidates
                        delegate: FluMenuItem {
                            required property var modelData
                            required property int index
                            text: (modelData.sourceName || modelData.source) + " · "
                                  + ((modelData.preview && modelData.preview.length > 0)
                                     ? modelData.preview[0] : modelData.name)
                            onClicked: player.useLyricCandidate(index)
                        }
                    }
                }
            }

            // ── 歌词 ────────────────────────────────────────
            ListView {
                id: lyricView
                objectName: "lyricView"
                anchors.fill: parent
                // 给标签栏（14+28）和下面的歌词工具条（6+24）留出位置
                anchors.topMargin: 88
                anchors.bottomMargin: 74
                // 左右留白取一样宽，居中排版才不会整体偏右
                anchors.leftMargin: 20
                anchors.rightMargin: 20
                visible: control.tab === 0
                clip: true
                spacing: 6
                model: player.lyricLines
                currentIndex: player.lyricIndex
                boundsBehavior: Flickable.StopAtBounds
                ScrollBar.vertical: FluScrollBar { }

                onCurrentIndexChanged: {
                    if (currentIndex >= 0 && count > 0)
                        positionViewAtIndex(currentIndex, ListView.Center)
                }

                Behavior on contentY {
                    NumberAnimation { duration: 320; easing.type: Easing.OutCubic }
                }

                delegate: Item {
                    id: lyricRow
                    required property var modelData
                    required property int index

                    width: lyricView.width
                    height: mainText.implicitHeight + (subText.visible ? subText.implicitHeight + 4 : 0) + 14

                    readonly property bool active: lyricRow.index === player.lyricIndex

                    // 逐字填充的三个前提：这一行是当前行、开关是开的、**而且这一行真的
                    // 有逐字数据**（网易云 yrc，或按行时间摊出来的伪动态）。缺一条就
                    // 退回原来的整行高亮 —— 没有数据的行硬做填充只会跟唱词脱节。
                    readonly property bool karaoke: lyricRow.active && settings.lyricDynamic
                                                    && lyricRow.modelData.dynamic === true

                    /*! 逐字着色：已唱的字是强调色，**正在唱的那个字**在「未唱色 → 强调色」
                        之间插值，剩下的还是未唱色。

                        为什么用富文本逐字着色，而不是「双层文本 + 裁剪」：Qt 6 的 Text
                        没有 positionToRectangle()（那是 TextEdit 才有的方法，实测
                        `Property 'positionToRectangle' of object QQuickText is not a
                        function`），要走裁剪就得换成两个 TextEdit 并手动刷新几何。
                        富文本这条路换行、省略号、对齐全都照旧生效，代价是填充边界按
                        字符推进（当前字有渐变，观感上与连续推进差别很小）。
                    */
                    function karaokeMarkup(progress) {
                        var text = lyricRow.modelData.text
                        var rest = '<font color="' + Theme.textPrimary + '">'
                        var sung = '<font color="' + Theme.accent + '">'
                        var i = Math.floor(progress)
                        if (!(progress > 0))
                            return rest + escapeText(text) + "</font>"
                        if (i >= text.length)
                            return sung + escapeText(text) + "</font>"
                        // 当前字的颜色按它在字内的进度插值
                        var mid = Theme.mix(Theme.accent, Theme.textPrimary, 1 - (progress - i))
                        return sung + escapeText(text.substring(0, i)) + "</font>"
                             + '<font color="' + mid + '">' + escapeText(text.charAt(i)) + "</font>"
                             + rest + escapeText(text.substring(i + 1)) + "</font>"
                    }

                    // 富文本里 & < > 是标记，歌词正文必须转义（歌词里出现「<」很正常）
                    function escapeText(value) {
                        return String(value).replace(/&/g, "&amp;")
                                            .replace(/</g, "&lt;")
                                            .replace(/>/g, "&gt;")
                    }

                    FluText {
                        id: mainText
                        objectName: "lyricMainText"
                        width: parent.width
                        text: lyricRow.karaoke
                            ? lyricRow.karaokeMarkup(player.lyricProgress)
                            : lyricRow.modelData.text
                        textFormat: lyricRow.karaoke ? Text.StyledText : Text.PlainText
                        font.pixelSize: lyricRow.active ? 19 : 15
                        font.weight: lyricRow.active ? Font.Bold : Font.Normal
                        // 逐字填充时每个字都带自己的颜色，这个 color 只在非逐字时生效
                        color: lyricRow.active && !lyricRow.karaoke
                            ? Theme.accent
                            : (lyricRow.index < player.lyricIndex ? Theme.textTertiary : Theme.textSecondary)
                        horizontalAlignment: control.lyricAlign
                        wrapMode: Text.WordWrap
                        elide: Text.ElideRight
                        maximumLineCount: 2
                        opacity: lyricRow.active ? 1.0 : 0.62

                        Behavior on font.pixelSize {
                            NumberAnimation { duration: Theme.durationNormal }
                        }
                        Behavior on opacity { NumberAnimation { duration: Theme.durationNormal } }
                    }

                    FluText {
                        id: subText
                        objectName: "lyricSubText"
                        width: parent.width
                        anchors.top: mainText.bottom
                        anchors.topMargin: 4
                        visible: lyricRow.modelData.sub !== ""
                        text: lyricRow.modelData.sub
                        font.pixelSize: 12
                        color: Theme.textTertiary
                        horizontalAlignment: control.lyricAlign
                        wrapMode: Text.WordWrap
                        elide: Text.ElideRight
                        maximumLineCount: 2
                        opacity: lyricRow.active ? 0.95 : 0.5
                    }
                }
            }

            // 无歌词占位
            ColumnLayout {
                anchors.centerIn: parent
                visible: control.tab === 0 && !player.hasLyrics
                spacing: 10

                FluIcon {
                    Layout.alignment: Qt.AlignHCenter
                    iconSource: FluentIcons.MusicInfo
                    iconSize: 40
                    iconColor: Theme.faintIcon
                }
                FluText {
                    Layout.alignment: Qt.AlignHCenter
                    text: player.loading ? "正在获取歌词…" : "暂无歌词"
                    font.pixelSize: 13
                    color: Theme.textTertiary
                }
            }

            // ── 歌曲百科 ────────────────────────────────────
            Flickable {
                id: wikiPane
                objectName: "songWikiPane"
                anchors.fill: parent
                anchors.topMargin: 58
                anchors.bottomMargin: 16
                anchors.leftMargin: 14
                anchors.rightMargin: 14
                visible: control.tab === 1
                clip: true
                contentWidth: width
                contentHeight: wikiColumn.height + 8
                boundsBehavior: Flickable.StopAtBounds
                ScrollBar.vertical: FluScrollBar { }

                ColumnLayout {
                    id: wikiColumn
                    width: wikiPane.width
                    spacing: 2

                    FluText {
                        Layout.leftMargin: 10
                        Layout.topMargin: 4
                        Layout.bottomMargin: 8
                        text: "音乐百科"
                        font.pixelSize: 16
                        font.weight: Font.DemiBold
                        color: Theme.textPrimary
                    }

                    Repeater {
                        model: wiki.rows
                        delegate: RowLayout {
                            objectName: "songWikiRow"
                            required property var modelData

                            Layout.fillWidth: true
                            Layout.leftMargin: 10
                            Layout.rightMargin: 10
                            Layout.topMargin: 5
                            Layout.bottomMargin: 5
                            spacing: 14

                            FluText {
                                Layout.preferredWidth: 68
                                Layout.alignment: Qt.AlignTop
                                text: modelData.label
                                font.pixelSize: 13
                                color: Theme.textTertiary
                            }

                            FluText {
                                Layout.fillWidth: true
                                text: modelData.value
                                font.pixelSize: 13
                                color: Theme.textPrimary
                                wrapMode: Text.WordWrap
                            }
                        }
                    }
                }
            }

            // 无百科占位（可能是还没开始播放，也可能网易云没收录）
            ColumnLayout {
                anchors.centerIn: parent
                visible: control.tab === 1 && !wiki.hasRows
                spacing: 10

                FluIcon {
                    Layout.alignment: Qt.AlignHCenter
                    iconSource: FluentIcons.KnowledgeArticle
                    iconSize: 40
                    iconColor: Theme.faintIcon
                }
                FluText {
                    Layout.alignment: Qt.AlignHCenter
                    text: wiki.loading ? "正在获取百科…" : wiki.hint
                    font.pixelSize: 13
                    color: Theme.textTertiary
                }
            }
        }
    }

    // ── 底部控制（进度 + 传输）──────────────────────────
    ColumnLayout {
        id: controls
        anchors {
            left: parent.left
            right: parent.right
            bottom: parent.bottom
            bottomMargin: 30
        }
        spacing: 16

        RowLayout {
            Layout.alignment: Qt.AlignHCenter
            Layout.preferredWidth: Math.min(720, control.width - 88)
            spacing: 12

            FluText {
                text: player.positionText
                font.pixelSize: 11
                color: Theme.textTertiary
                Layout.preferredWidth: 44
                horizontalAlignment: Text.AlignRight
            }

            FluSlider {
                Layout.fillWidth: true
                Layout.alignment: Qt.AlignVCenter
                from: 0
                to: player.duration > 0 ? player.duration : 1
                value: player.duration > 0 ? player.position : 0
                enabled: player.duration > 0
                tooltipEnabled: false
                onMoved: function (value) {
                    if (player.duration > 0)
                        player.seek(Math.round(value))
                }
            }

            FluText {
                text: player.durationText
                font.pixelSize: 11
                color: Theme.textTertiary
                Layout.preferredWidth: 44
            }
        }

        RowLayout {
            Layout.alignment: Qt.AlignHCenter
            spacing: 26

            FluIconButton {
                Layout.preferredWidth: 36
                Layout.preferredHeight: 36
                iconSize: 16
                iconSource: {
                    switch (player.mode) {
                    case 0: return FluentIcons.RepeatOff
                    case 1: return FluentIcons.RepeatAll
                    case 2: return FluentIcons.RepeatOne
                    default: return FluentIcons.Shuffle
                    }
                }
                iconColor: player.mode === 0 ? Theme.textSecondary : Theme.accent
                text: player.modeLabel
                onClicked: player.cycleMode()
            }

            FluIconButton {
                Layout.preferredWidth: 46
                Layout.preferredHeight: 46
                iconSize: 22
                iconSource: FluentIcons.Previous
                text: "上一首"
                onClicked: player.previous()
            }

            Rectangle {
                Layout.preferredWidth: 58
                Layout.preferredHeight: 58
                radius: 29
                gradient: Gradient {
                    GradientStop { position: 0.0; color: Theme.accent }
                    GradientStop { position: 1.0; color: Theme.accentGradientEnd }
                }
                scale: bigPlayMouse.pressed ? 0.94 : (bigPlayMouse.containsMouse ? 1.04 : 1.0)
                Behavior on scale { NumberAnimation { duration: Theme.durationFast } }

                FluProgressRing {
                    anchors.centerIn: parent
                    width: 28
                    height: 28
                    strokeWidth: 3
                    color: Theme.accentText
                    visible: player.loading
                }

                FluIcon {
                    anchors.centerIn: parent
                    visible: !player.loading
                    iconSource: player.playing ? FluentIcons.Pause : FluentIcons.PlaySolid
                    iconSize: 22
                    iconColor: Theme.accentText
                }

                MouseArea {
                    id: bigPlayMouse
                    anchors.fill: parent
                    hoverEnabled: true
                    cursorShape: Qt.PointingHandCursor
                    onClicked: player.toggle()
                }
            }

            FluIconButton {
                Layout.preferredWidth: 46
                Layout.preferredHeight: 46
                iconSize: 22
                iconSource: FluentIcons.Next
                text: "下一首"
                onClicked: player.next()
            }

            // 收起 / 展开右侧卡片（歌词与百科在一起），收起后封面区水平居中
            FluIconButton {
                objectName: "nowPlayingPanelToggle"
                Layout.preferredWidth: 36
                Layout.preferredHeight: 36
                iconSize: 16
                iconSource: FluentIcons.MusicInfo
                iconColor: control.showLyrics ? Theme.accent : Theme.textSecondary
                text: control.showLyrics ? "隐藏歌词与百科" : "显示歌词与百科"
                onClicked: control.showLyrics = !control.showLyrics
            }
        }
    }

    // 封面「另存为」（见 components/CoverSaveDialog.qml）
    CoverSaveDialog {
        id: coverSaveDialog
    }
}
