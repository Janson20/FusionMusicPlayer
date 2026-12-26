import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import FluentUI
import ".."

/*!
    协议正文查看区：用户协议 / 隐私声明切换、版本信息与可滚动 Markdown 正文。
    首次同意窗口与设置里的只读查看窗口共用这一份，避免两处排版分叉。
*/
Item {
    id: root

    //: "terms" 用户协议 | "privacy" 隐私声明
    property string currentTab: "terms"
    readonly property bool isTerms: currentTab !== "privacy"
    readonly property string currentText: isTerms ? legal.termsText : legal.privacyText
    readonly property string versionLabel: isTerms ? legal.termsVersion : legal.privacyVersion
    readonly property string dateLabel: isTerms ? legal.termsEffectiveDate : legal.privacyEffectiveDate

    readonly property var tabs: [
        { id: "terms", name: "用户协议" },
        { id: "privacy", name: "隐私声明" }
    ]

    function switchTab(tabId) {
        if (tabId === currentTab)
            return
        currentTab = tabId
        flick.contentY = 0
    }

    onCurrentTabChanged: flick.contentY = 0

    ColumnLayout {
        anchors.fill: parent
        spacing: 10

        RowLayout {
            Layout.fillWidth: true
            spacing: 8

            Repeater {
                model: root.tabs
                delegate: Rectangle {
                    required property var modelData
                    objectName: "legalTab_" + modelData.id
                    implicitWidth: tabLabel.implicitWidth + 28
                    implicitHeight: 34
                    radius: Theme.radiusSmall
                    color: root.currentTab === modelData.id
                        ? Theme.accent
                        : (tabMouse.containsMouse ? Theme.chipBg : "transparent")
                    border.width: 1
                    border.color: root.currentTab === modelData.id ? Theme.accent : Theme.border

                    FluText {
                        id: tabLabel
                        anchors.centerIn: parent
                        text: modelData.name
                        font.pixelSize: 12
                        font.weight: root.currentTab === modelData.id ? Font.DemiBold : Font.Normal
                        color: root.currentTab === modelData.id ? Theme.accentText : Theme.textSecondary
                    }

                    MouseArea {
                        id: tabMouse
                        anchors.fill: parent
                        hoverEnabled: true
                        cursorShape: Qt.PointingHandCursor
                        onClicked: root.switchTab(modelData.id)
                    }
                }
            }

            Item { Layout.fillWidth: true }

            FluText {
                text: "版本 " + root.versionLabel + " · 生效日期 " + root.dateLabel
                font.pixelSize: 11
                color: Theme.textTertiary
            }
        }

        Rectangle {
            Layout.fillWidth: true
            Layout.fillHeight: true
            radius: Theme.radius
            color: Theme.cardBg
            border.width: 1
            border.color: Theme.border
            clip: true

            Flickable {
                id: flick
                anchors.fill: parent
                anchors.margins: 1
                clip: true
                contentWidth: width
                contentHeight: docText.implicitHeight + 44
                boundsBehavior: Flickable.StopAtBounds
                flickableDirection: Flickable.VerticalFlick
                ScrollBar.vertical: FluScrollBar { }

                FluText {
                    id: docText
                    objectName: "legalDocumentText"
                    x: 22
                    y: 20
                    width: flick.width - 44
                    text: root.currentText
                    textFormat: Text.MarkdownText
                    wrapMode: Text.WordWrap
                    color: Theme.textPrimary
                    font.pixelSize: 13
                    lineHeight: 1.55
                    onLinkActivated: function (link) { Qt.openUrlExternally(link) }
                }
            }
        }
    }
}