// 胶囊按钮：一行小字 + 点击。歌单导入进度、歌词偏移这些「临时工具条」都用它，
// 免得每处再抄一遍圆角、悬停与按下反馈（AGENTS.md：同一套 UI 不许写两遍）。
import QtQuick
import QtQuick.Layouts
import FluentUI
import ".."

Rectangle {
    id: control
    objectName: "chipButton"

    property string text: ""
    property bool active: false
    signal clicked()

    implicitWidth: label.implicitWidth + 18
    implicitHeight: 24
    radius: 12
    color: {
        if (!control.enabled)
            return Theme.chipBg
        if (control.active)
            return Theme.accent
        return mouse.containsMouse ? Theme.accentSoft : Theme.chipBg
    }
    opacity: control.enabled ? 1.0 : 0.45

    Behavior on color { ColorAnimation { duration: Theme.durationFast } }

    FluText {
        id: label
        anchors.centerIn: parent
        text: control.text
        font.pixelSize: 11
        font.weight: control.active ? Font.DemiBold : Font.Normal
        color: control.active ? Theme.accentText : Theme.textSecondary
    }

    MouseArea {
        id: mouse
        anchors.fill: parent
        hoverEnabled: true
        enabled: control.enabled
        cursorShape: Qt.PointingHandCursor
        onClicked: control.clicked()
    }
}
