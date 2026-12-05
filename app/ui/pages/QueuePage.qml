import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import FluentUI
import ".."
import "../components"

/*!
    播放队列页：查看 / 跳转 / 调整顺序 / 删除。
*/
Item {
    id: control

    // 多选：队列页原先只有「双击播放 + 上下移 + 删一条」。整理几十首的队列时
    // 一条条删太慢，所以给一个显式的多选模式 —— 只在模式里改变点击语义，
    // 不和原有的双击播放、上下移抢操作。
    property bool selectionMode: false
    property var selectedItems: []

    function hasSelection(uid) {
        for (var i = 0; i < selectedItems.length; i++) {
            if (selectedItems[i].uid === uid)
                return true
        }
        return false
    }

    function toggleSelection(track) {
        var next = []
        var found = false
        for (var i = 0; i < selectedItems.length; i++) {
            if (selectedItems[i].uid === track.uid)
                found = true
            else
                next.push(selectedItems[i])
        }
        if (!found && track && track.uid)
            next.push(track)
        selectedItems = next
    }

    function clearSelection() {
        selectedItems = []
        selectionMode = false
    }

    function selectAll() {
        selectedItems = player.queueItems.slice(0, player.queueItems.length)
    }

    function selectedUidList() {
        var out = []
        for (var i = 0; i < selectedItems.length; i++)
            out.push(selectedItems[i].uid)
        return out
    }

    function removeSelected() {
        var count = player.removeQueueUids(selectedUidList())
        if (count > 0)
            app.info("已从队列移除 " + count + " 首")
        clearSelection()
    }

    function favoriteSelected() {
        var count = library.addManyToFavorites(selectedItems)
        if (count > 0)
            app.info("已添加 " + count + " 首到「我喜欢的音乐」")
        else
            app.warn("选中的歌曲都已经收藏过了")
        clearSelection()
    }

    ColumnLayout {
        anchors.fill: parent
        anchors.margins: 24
        spacing: 14

        SectionHeader {
            Layout.fillWidth: true
            title: "当前播放队列"
            subtitle: player.queueCount + " 首 · " + player.modeLabel
            actionText: player.queueCount > 0 ? "清空队列" : ""
            onActionTriggered: clearDialog.open()
        }

        // 多选工具条
        RowLayout {
            Layout.fillWidth: true
            spacing: 8
            visible: player.queueCount > 0

            FluButton {
                objectName: "queueSelectToggle"
                text: control.selectionMode ? "完成" : "多选"
                onClicked: {
                    if (control.selectionMode)
                        control.clearSelection()
                    else
                        control.selectionMode = true
                }
            }

            FluText {
                Layout.fillWidth: true
                text: control.selectionMode
                      ? ("已选 " + control.selectedItems.length + " 首")
                      : "双击播放；↑ ↓ 调整顺序"
                font.pixelSize: 11
                color: Theme.textTertiary
                elide: Text.ElideRight
            }

            ChipButton {
                text: "全选"
                visible: control.selectionMode
                onClicked: control.selectAll()
            }
            FluButton {
                objectName: "queueFavoriteSelected"
                text: "收藏选中"
                visible: control.selectionMode
                enabled: control.selectedItems.length > 0
                onClicked: control.favoriteSelected()
            }
            FluButton {
                objectName: "queueRemoveSelected"
                text: "移除选中"
                visible: control.selectionMode
                enabled: control.selectedItems.length > 0
                onClicked: control.removeSelected()
            }
        }

        CardPanel {
            Layout.fillWidth: true
            Layout.fillHeight: true

            ListView {
                id: queueList
                anchors.fill: parent
                anchors.margins: 6
                clip: true
                spacing: 2
                model: player.queueItems
                boundsBehavior: Flickable.StopAtBounds
                ScrollBar.vertical: FluScrollBar { }

                delegate: Rectangle {
                    id: qRow
                    required property var modelData
                    required property int index

                    readonly property bool checked: control.hasSelection(modelData.uid)

                    width: queueList.width
                    height: 52
                    radius: Theme.radiusSmall
                    color: control.selectionMode && checked
                        ? Theme.accentSoft
                        : (player.queueIndex === index
                           ? Theme.accentSoft
                           : (qMouse.containsMouse ? Theme.cardHover : "transparent"))
                    Behavior on color { ColorAnimation { duration: Theme.durationFast } }

                    RowLayout {
                        anchors.fill: parent
                        anchors.leftMargin: 10
                        anchors.rightMargin: 6
                        spacing: 12

                        // 多选模式下序号位换成勾选圈
                        Item {
                            Layout.preferredWidth: 26
                            Layout.preferredHeight: 26
                            Layout.alignment: Qt.AlignVCenter

                            FluText {
                                anchors.centerIn: parent
                                visible: !control.selectionMode
                                text: (index + 1)
                                font.pixelSize: 12
                                color: player.queueIndex === index ? Theme.accent : Theme.textTertiary
                            }

                            Rectangle {
                                anchors.centerIn: parent
                                width: 16
                                height: 16
                                radius: 8
                                visible: control.selectionMode
                                color: qRow.checked ? Theme.accent : "transparent"
                                border.width: 1
                                border.color: qRow.checked ? Theme.accent : Theme.border

                                FluIcon {
                                    anchors.centerIn: parent
                                    visible: qRow.checked
                                    iconSource: FluentIcons.CheckMark
                                    iconSize: 10
                                    iconColor: Theme.accentText
                                }
                            }
                        }

                        CoverArt {
                            Layout.preferredWidth: 36
                            Layout.preferredHeight: 36
                            Layout.alignment: Qt.AlignVCenter
                            radiusSize: Theme.radiusSmall
                            source: modelData.cover
                        }

                        ColumnLayout {
                            Layout.fillWidth: true
                            spacing: 3

                            FluText {
                                Layout.fillWidth: true
                                text: modelData.name
                                font.pixelSize: 13
                                font.weight: player.queueIndex === index ? Font.DemiBold : Font.Normal
                                color: player.queueIndex === index ? Theme.accent : Theme.textPrimary
                                elide: Text.ElideRight
                            }
                            FluText {
                                Layout.fillWidth: true
                                text: modelData.singer !== ""
                                    ? modelData.singer + "  ·  " + modelData.album
                                    : modelData.album
                                font.pixelSize: 11
                                color: Theme.textTertiary
                                elide: Text.ElideRight
                            }
                        }

                        VipBadge {
                            visible: modelData.vip === true
                            Layout.alignment: Qt.AlignVCenter
                        }

                        FluText {
                            Layout.alignment: Qt.AlignVCenter
                            text: modelData.sourceText
                            font.pixelSize: 10
                            color: Theme.textTertiary
                        }

                        FluText {
                            Layout.preferredWidth: 46
                            Layout.alignment: Qt.AlignVCenter
                            horizontalAlignment: Text.AlignRight
                            text: modelData.durationText
                            font.pixelSize: 11
                            color: Theme.textTertiary
                        }

                        FluIconButton {
                            Layout.preferredWidth: 28
                            Layout.preferredHeight: 28
                            Layout.alignment: Qt.AlignVCenter
                            iconSize: 13
                            iconSource: FluentIcons.ChevronUp
                            iconColor: Theme.textSecondary
                            text: "上移"
                            opacity: qMouse.containsMouse ? 1 : 0
                            enabled: index > 0
                            onClicked: player.moveQueueItem(index, index - 1)
                        }

                        FluIconButton {
                            Layout.preferredWidth: 28
                            Layout.preferredHeight: 28
                            Layout.alignment: Qt.AlignVCenter
                            iconSize: 13
                            iconSource: FluentIcons.ChevronDown
                            iconColor: Theme.textSecondary
                            text: "下移"
                            opacity: qMouse.containsMouse ? 1 : 0
                            enabled: index < queueList.count - 1
                            onClicked: player.moveQueueItem(index, index + 1)
                        }

                        FluIconButton {
                            Layout.preferredWidth: 28
                            Layout.preferredHeight: 28
                            Layout.alignment: Qt.AlignVCenter
                            iconSize: 13
                            iconSource: FluentIcons.Delete
                            iconColor: Theme.textSecondary
                            text: "从队列移除"
                            opacity: qMouse.containsMouse ? 1 : 0
                            onClicked: player.removeQueueIndex(index)
                        }
                    }

                    MouseArea {
                        id: qMouse
                        anchors.fill: parent
                        anchors.rightMargin: 100
                        hoverEnabled: true
                        cursorShape: Qt.PointingHandCursor
                        onClicked: {
                            if (control.selectionMode)
                                control.toggleSelection(modelData)
                        }
                        onDoubleClicked: {
                            if (!control.selectionMode)
                                player.playQueueAt(index)
                        }
                    }
                }

                EmptyState {
                    anchors.fill: parent
                    visible: queueList.count === 0
                    iconSource: FluentIcons.List
                    title: "播放队列是空的"
                    description: "在搜索页双击歌曲，或右键选择「添加到播放队列」"
                }
            }
        }
    }

    FluContentDialog {
        id: clearDialog
        title: "清空播放队列"
        message: "确定要清空当前播放队列吗？"
        positiveText: "清空"
        negativeText: "取消"
        buttonFlags: FluContentDialogType.NegativeButton | FluContentDialogType.PositiveButton
        onPositiveClicked: {
            player.clearQueue()
            close()
        }
    }
}
