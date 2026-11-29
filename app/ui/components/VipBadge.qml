import QtQuick
import FluentUI
import ".."

/*!
    会员 / 付费曲目的「VIP」角标。

    与音质、音源角标同一层级：小字、圆角、实色底。颜色固定金色（见
    Theme.vipGold），不跟随用户主色 —— 会员标记说明的是**内容**要会员，
    不是界面强调。

    QML 侧只吃 `vip` 布尔；判定在 Python 音源层完成（映射见 README「VIP 标记」）。
    需要跟别处更大的角标对齐时，调用方可覆盖 `implicitHeight` / `fontSize`。
*/
Rectangle {
    id: control

    objectName: "vipBadge"

    property string label: "VIP"
    property int fontSize: 9

    implicitWidth: labelText.implicitWidth + 12
    implicitHeight: 16
    radius: height / 2
    color: Theme.vipSoft
    border.width: 1
    border.color: Theme.vipBorder

    FluText {
        id: labelText
        anchors.centerIn: parent
        text: control.label
        font.pixelSize: control.fontSize
        font.weight: Font.DemiBold
        color: Theme.vipGold
    }
}
