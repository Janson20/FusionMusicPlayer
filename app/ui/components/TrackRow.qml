import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import FluentUI
import ".."
import "../ArtistNames.js" as ArtistNames

/*!
    曲目行：列表中的单首歌曲。

    作为 ListView delegate 使用，通过 `required property` 接收模型角色
    （`TrackListModel` 暴露 uid/name/singer/album/durationText 等）。
*/
Rectangle {
    id: control

    objectName: "trackRow"

    required property int index
    required property string uid
    required property string name
    required property string singer
    required property string album
    required property string albumId
    required property string durationText
    required property string cover
    required property string sourceText
    required property bool isLocal
    required property bool isOriginal
    required property string originalName
    required property string bestQuality
    required property string qualityShort
    // 会员 / 付费曲目：由音源层判定（见 README「VIP 标记」）
    required property bool vip
    //: 歌单导入时没匹配到可播放版本（占位曲目，右键可以重新匹配）
    required property bool missing
    // 推荐理由（漫游流才有，别的列表是空串）
    required property string reason
    // 供右键菜单构造完整曲目数据使用
    required property string source
    required property string songmid
    required property int interval

    property bool isCurrent: false
    property bool showCover: true
    property bool showIndex: true
    property bool showSource: true
    property bool showAlbum: true
    // 多选：进入了多选模式时行首显示勾选框，整行点击变成「切换选中」
    property bool selectionMode: false
    property bool selected: false

    signal activated
    signal favoriteRequested
    signal artistRequested(string name)
    signal albumRequested(string albumId, string albumName)
    signal menuRequested(real globalX, real globalY)
    //: 请求切换选中；``range`` 为真表示按 Shift 做区间选择
    signal selectionRequested(bool range)

    height: 52
    radius: Theme.radiusSmall
    color: {
        if (control.selected)
            return Theme.accentSoft
        if (control.isCurrent)
            return Theme.accentSoft
        if (rowMouse.containsMouse)
            return Theme.cardHover
        return "transparent"
    }
    Behavior on color { ColorAnimation { duration: Theme.durationFast } }

    // 正在播放指示
    Rectangle {
        width: 3
        height: 22
        radius: 1.5
        color: Theme.accent
        visible: control.isCurrent
        anchors {
            left: parent.left
            verticalCenter: parent.verticalCenter
        }
    }

    // 整行的点击 / 右键区域。必须声明在内容之前：行里的歌手名链接要压在它
    // 上面才收得到点击（否则点歌手名会被整行的「播放」抢走）。
    MouseArea {
        id: rowMouse
        anchors.fill: parent
        anchors.rightMargin: 74
        hoverEnabled: true
        acceptedButtons: Qt.LeftButton | Qt.RightButton
        cursorShape: Qt.PointingHandCursor
        onClicked: function (mouse) {
            if (mouse.button !== Qt.LeftButton) {
                control.menuRequested(mouse.x, mouse.y)
                return
            }
            // Ctrl 点击在任何时候都是「切换选中」；进入多选后单击即切换，
            // Shift 做区间选择。没进入多选时保持原来的「单击播放」。
            if (mouse.modifiers & Qt.ControlModifier)
                control.selectionRequested(false)
            else if (control.selectionMode)
                control.selectionRequested((mouse.modifiers & Qt.ShiftModifier) !== 0)
            else
                control.activated()
        }
        onDoubleClicked: control.activated()
    }

    RowLayout {
        anchors.fill: parent
        anchors.leftMargin: 10
        anchors.rightMargin: 8
        spacing: 12

        // ── 勾选框（多选模式）───────────────────────────
        // 外层 Item 的宽度**始终占位**：只把里面的框藏起来，进入 / 退出多选时
        // 整行内容不会左右跳动。
        Item {
            Layout.preferredWidth: 18
            Layout.preferredHeight: 18
            Layout.alignment: Qt.AlignVCenter

            Rectangle {
                objectName: "trackRowCheck"
                anchors.fill: parent
                visible: control.selectionMode
                radius: 4
                color: control.selected ? Theme.accent : "transparent"
                border.width: 1
                border.color: control.selected ? Theme.accent : Theme.textTertiary

                FluIcon {
                    anchors.centerIn: parent
                    visible: control.selected
                    iconSource: FluentIcons.CheckMark
                    iconSize: 11
                    iconColor: Theme.accentText
                }

                MouseArea {
                    anchors.fill: parent
                    cursorShape: Qt.PointingHandCursor
                    onClicked: control.selectionRequested(false)
                }
            }
        }

        // ── 序号 / 封面 ─────────────────────────────────
        Item {
            Layout.preferredWidth: control.showCover ? 36 : 24
            Layout.preferredHeight: 36
            Layout.alignment: Qt.AlignVCenter

            CoverArt {
                anchors.fill: parent
                visible: control.showCover
                source: control.cover
                radiusSize: Theme.radiusSmall
            }

            FluText {
                anchors.centerIn: parent
                visible: !control.showCover || !control.showIndex
                text: String(control.index + 1)
                font.pixelSize: 12
                color: control.isCurrent ? Theme.accent : Theme.textTertiary
            }
        }

        // ── 标题 / 歌手 ─────────────────────────────────
        ColumnLayout {
            Layout.fillWidth: true
            Layout.minimumWidth: 120
            spacing: 3

            RowLayout {
                Layout.fillWidth: true
                spacing: 6

                FluText {
                    text: control.name
                    font.pixelSize: 13
                    font.weight: control.isCurrent ? Font.DemiBold : Font.Normal
                    color: control.isCurrent ? Theme.accent : Theme.textPrimary
                    elide: Text.ElideRight
                    Layout.fillWidth: true
                }

                // 会员 / 付费标记
                VipBadge {
                    visible: control.vip
                    Layout.alignment: Qt.AlignVCenter
                }

                // 未匹配（歌单导入时没找到可播放版本）
                Rectangle {
                    objectName: "trackMissingBadge"
                    visible: control.missing
                    Layout.preferredWidth: missingText.implicitWidth + 12
                    Layout.preferredHeight: 16
                    radius: 8
                    color: Theme.chipBg
                    border.width: 1
                    border.color: Theme.border
                    FluText {
                        id: missingText
                        anchors.centerIn: parent
                        text: "未匹配"
                        font.pixelSize: 9
                        color: Theme.warning
                    }
                }

                // 原唱徽标
                Rectangle {
                    visible: control.isOriginal
                    Layout.preferredWidth: origText.implicitWidth + 12
                    Layout.preferredHeight: 16
                    radius: 8
                    color: Theme.accentSoft
                    FluText {
                        id: origText
                        anchors.centerIn: parent
                        text: control.originalName !== "" ? ("原唱 · " + control.originalName) : "原唱"
                        font.pixelSize: 9
                        color: Theme.accent
                    }
                }

                // 推荐理由（漫游）
                Rectangle {
                    objectName: "trackRowReason"
                    visible: control.reason !== ""
                    Layout.preferredWidth: reasonText.implicitWidth + 12
                    Layout.preferredHeight: 16
                    radius: 8
                    color: Theme.chipBg
                    FluText {
                        id: reasonText
                        anchors.centerIn: parent
                        text: control.reason
                        font.pixelSize: 9
                        color: Theme.textSecondary
                    }
                }
            }

            // 歌手名逐个可点（进歌手页），专辑名跟在后面
            // 歌手多于 3 位时只铺开前 3 位 + 「等 N 人」：整行是不会换行的
            // RowLayout，十几个歌手会把时长 / 按钮挤出可视区（完整列表在本行的
            // 右键菜单「查看歌手」里，所以这里的「等 N 人」不做交互）。
            //
            // 外面这层 Item 把子行的宽度**夹在本行之内**：光给子项 Layout.fillWidth
            // 是不够的 —— 那样布局会把多出来的宽度分给歌手名，专辑名就被推到
            // 行尾去了（看着像两个不相干的字段）。宽度取 min(自身所需, 可用)，
            // 放得下就自然排、放不下才逐项省略。
            Item {
                Layout.fillWidth: true
                Layout.preferredHeight: artistRow.implicitHeight

                RowLayout {
                    id: artistRow
                    anchors.left: parent.left
                    width: Math.min(implicitWidth, parent.width)
                    spacing: 0

                    ArtistLinkRow {
                        Layout.fillWidth: true
                        source: ArtistNames.split(control.singer)
                        limit: 3
                        objectPrefix: "trackRowArtist"
                        stretchLinks: true
                        linkMaxWidth: 190
                        moreMaxWidth: 64
                        menuEnabled: false
                        onArtistActivated: function (id, name) { control.artistRequested(name) }
                    }

                    // 歌手与专辑之间的「 · 」：同样要独立成项，不能拼进专辑名里
                    // （拼进去的话悬停时下划线会把它一起划上，看着像专辑名的一部分）
                    FluText {
                        objectName: "trackRowAlbumSep"
                        Layout.alignment: Qt.AlignVCenter
                        Layout.leftMargin: 5
                        Layout.rightMargin: 5
                        visible: control.showAlbum && control.album !== ""
                                 && control.singer !== ""
                        text: "·"
                        font.pixelSize: 11
                        color: Theme.textTertiary
                    }

                    FluText {
                        objectName: "trackRowAlbumLink"
                        Layout.alignment: Qt.AlignVCenter
                        Layout.maximumWidth: 240
                        visible: control.showAlbum && control.album !== ""
                        text: control.album
                        font.pixelSize: 11
                        font.underline: albumMouse.containsMouse
                        color: albumMouse.containsMouse ? Theme.accent : Theme.textTertiary
                        elide: Text.ElideRight

                        MouseArea {
                            id: albumMouse
                            anchors.fill: parent
                            hoverEnabled: true
                            cursorShape: Qt.PointingHandCursor
                            onClicked: control.albumRequested(control.albumId, control.album)
                        }
                    }
                }
            }
        }

        // ── 音源 / 音质 ─────────────────────────────────
        Rectangle {
            visible: control.showSource
            Layout.preferredWidth: srcText.implicitWidth + 14
            Layout.preferredHeight: 18
            Layout.alignment: Qt.AlignVCenter
            radius: 9
            color: Theme.chipBg
            FluText {
                id: srcText
                anchors.centerIn: parent
                text: control.sourceText
                font.pixelSize: 10
                color: Theme.textSecondary
            }
        }

        FluText {
            visible: control.bestQuality !== "" && control.bestQuality !== "128k"
            Layout.alignment: Qt.AlignVCenter
            text: control.qualityShort
            font.pixelSize: 10
            color: Theme.accent
        }

        FluText {
            Layout.preferredWidth: 46
            Layout.alignment: Qt.AlignVCenter
            horizontalAlignment: Text.AlignRight
            text: control.durationText
            font.pixelSize: 11
            color: Theme.textTertiary
        }

        // ── 操作 ────────────────────────────────────────
        FluIconButton {
            Layout.preferredWidth: 30
            Layout.preferredHeight: 30
            Layout.alignment: Qt.AlignVCenter
            iconSize: 14
            radius: Theme.radiusSmall
            iconSource: FluentIcons.More
            iconColor: Theme.textSecondary
            text: "更多"
            opacity: rowMouse.containsMouse || hovered ? 1 : 0
            onClicked: control.menuRequested(control.width, control.height)
        }
    }
}
