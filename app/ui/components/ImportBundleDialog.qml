import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import FluentUI
import ".."

/*!
    导入数据包前的确认框。

    必须让用户看见「这一包是从哪儿来的、里面有多少东西、会怎么合」，因为导入是
    一次覆盖性的操作：整体替换会丢掉现有歌单，合并则可能把两边的历史混在一起。
    两种模式的差别写在选项下面，而不是只给一句「确定吗」。
*/
Popup {
    id: dialog
    objectName: "importBundleDialog"

    property var preview: ({})
    property string fileName: ""
    property string mode: "merge"

    signal confirmed(string mode)
    signal cancelled

    function openWith(data, name) {
        dialog.preview = data || ({})
        dialog.fileName = name || ""
        dialog.mode = "merge"
        dialog.open()
    }

    anchors.centerIn: Overlay.overlay
    width: 460
    padding: 0
    modal: true
    focus: true
    closePolicy: Popup.CloseOnEscape

    Overlay.modal: Rectangle { color: Theme.scrim }

    enter: Transition {
        NumberAnimation { property: "opacity"; from: 0; to: 1; duration: Theme.durationFast }
    }
    exit: Transition {
        NumberAnimation { property: "opacity"; from: 1; to: 0; duration: Theme.durationFast }
    }

    background: Rectangle {
        color: Theme.overlayBg
        radius: Theme.radiusLarge
        border.width: 1
        border.color: Theme.border
        FluShadow { radius: Theme.radiusLarge }
    }

    contentItem: ColumnLayout {
        spacing: 14

        FluText {
            Layout.fillWidth: true
            Layout.leftMargin: 22
            Layout.rightMargin: 22
            Layout.topMargin: 20
            text: "导入数据包"
            font.pixelSize: 18
            font.weight: Font.DemiBold
            color: Theme.textPrimary
        }

        FluText {
            Layout.fillWidth: true
            Layout.leftMargin: 22
            Layout.rightMargin: 22
            text: dialog.fileName !== "" ? dialog.fileName : "（未选择文件）"
            font.pixelSize: 11
            color: Theme.textTertiary
            elide: Text.ElideMiddle
        }

        // 内容摘要
        Rectangle {
            Layout.fillWidth: true
            Layout.leftMargin: 22
            Layout.rightMargin: 22
            Layout.preferredHeight: summary.implicitHeight + 24
            radius: Theme.radius
            color: Theme.chipBg

            ColumnLayout {
                id: summary
                anchors.fill: parent
                anchors.margins: 12
                spacing: 4

                FluText {
                    Layout.fillWidth: true
                    text: "来源：" + (dialog.preview.platform === "android" ? "Android 客户端" : "桌面客户端")
                          + " · 版本 " + (dialog.preview.appVersion || "未知")
                    font.pixelSize: 11
                    color: Theme.textSecondary
                }
                FluText {
                    Layout.fillWidth: true
                    text: "歌单 " + (dialog.preview.playlists || 0) + " 个 · 收藏 "
                          + (dialog.preview.favorites || 0) + " 首 · 历史 "
                          + (dialog.preview.history || 0) + " 条 · 歌词校准 "
                          + (dialog.preview.lyricOverrides || 0) + " 首"
                    font.pixelSize: 11
                    color: Theme.textSecondary
                    wrapMode: Text.WordWrap
                }
                FluText {
                    Layout.fillWidth: true
                    visible: dialog.preview.includesConfig === true
                    text: "包含设置项：选「整体替换」时会一并覆盖本机设置"
                    font.pixelSize: 11
                    color: Theme.warning
                    wrapMode: Text.WordWrap
                }
            }
        }

        // 两种导入方式
        ColumnLayout {
            Layout.fillWidth: true
            Layout.leftMargin: 22
            Layout.rightMargin: 22
            spacing: 2

            FluRadioButton {
                text: "合并导入（推荐）"
                checked: dialog.mode === "merge"
                clickListener: function () { dialog.mode = "merge" }
            }
            FluText {
                Layout.fillWidth: true
                Layout.leftMargin: 28
                text: "保留现有数据，按曲目 / 歌单 id 取并集；设置不会被覆盖"
                font.pixelSize: 11
                color: Theme.textTertiary
                wrapMode: Text.WordWrap
            }

            FluRadioButton {
                Layout.topMargin: 6
                text: "整体替换"
                checked: dialog.mode === "replace"
                clickListener: function () { dialog.mode = "replace" }
            }
            FluText {
                Layout.fillWidth: true
                Layout.leftMargin: 28
                text: "用包里的内容覆盖本地歌单 / 收藏 / 历史；导入前会自动备份现有数据"
                font.pixelSize: 11
                color: Theme.textTertiary
                wrapMode: Text.WordWrap
            }
        }

        RowLayout {
            Layout.fillWidth: true
            Layout.leftMargin: 22
            Layout.rightMargin: 22
            Layout.bottomMargin: 20
            spacing: 10

            Item { Layout.fillWidth: true }

            FluButton {
                text: "取消"
                onClicked: {
                    dialog.close()
                    dialog.cancelled()
                }
            }
            FluButton {
                objectName: "importBundleConfirm"
                text: "开始导入"
                enabled: dialog.fileName !== ""
                onClicked: {
                    dialog.close()
                    dialog.confirmed(dialog.mode)
                }
            }
        }
    }
}
