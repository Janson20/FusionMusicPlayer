import QtQuick
import QtQuick.Layouts
import FluentUI
import ".."
import "../components"

/*! 设置 → 关于里的只读协议查看窗口，复用 LegalDocumentPane。 */
AppWindow {
    id: window

    title: "用户协议与隐私声明"
    wantWidth: 860
    wantHeight: 660
    wantMinWidth: 720
    wantMinHeight: 520
    showMaximize: true

    function showDocument(kind) {
        pane.currentTab = kind === "privacy" ? "privacy" : "terms"
        openWindow()
    }

    ColumnLayout {
        anchors.fill: parent
        anchors.leftMargin: 24
        anchors.rightMargin: 24
        anchors.topMargin: 20
        anchors.bottomMargin: 18
        spacing: 14

        LegalDocumentPane {
            id: pane
            Layout.fillWidth: true
            Layout.fillHeight: true
        }

        RowLayout {
            Layout.fillWidth: true
            Item { Layout.fillWidth: true }
            FluButton {
                objectName: "closeLegalViewerButton"
                text: "关闭"
                onClicked: window.visible = false
            }
        }
    }
}