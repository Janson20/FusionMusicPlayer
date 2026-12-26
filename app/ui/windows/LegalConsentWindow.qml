import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import FluentUI
import ".."
import "../components"

/*!
    首次启动 / 协议版本更新时的阻断式同意窗口。
    未同意前不加载主界面、不启动网络；关闭标题栏按钮等同于拒绝并退出。
*/
FluWindow {
    id: window

    readonly property var fitted: app.fitWindow(920, 700, 760, 560)
    width: fitted.width
    height: fitted.height
    minimumWidth: Math.min(760, fitted.width)
    minimumHeight: Math.min(560, fitted.height)

    title: "用户协议与隐私声明"
    windowIcon: ""
    showMaximize: false
    showStayTop: false
    closeDestory: false
    closeListener: function (event) {
        event.accepted = false
        legal.decline()
    }

    property bool agreed: false
    property bool accepting: false

    background: Component {
        Rectangle { color: Theme.windowBg }
    }

    FluColorSet {
        id: accentSet
        darkest: "#3A1D8F"
        darker: "#4C27B8"
        dark: "#6C4DF6"
        normal: "#7C5CFF"
        light: "#9B82FF"
        lighter: "#BCA9FF"
        lightest: "#DED5FF"
    }

    function applyTheme() {
        var mode = settings.theme
        if (mode === "dark")
            FluTheme.darkMode = FluThemeType.Dark
        else if (mode === "light")
            FluTheme.darkMode = FluThemeType.Light
        else
            FluTheme.darkMode = app.systemDark ? FluThemeType.Dark : FluThemeType.Light
        Theme.animations = settings.animations
        var c = Qt.color(settings.accent)
        accentSet.darkest = Qt.darker(c, 2.0)
        accentSet.darker = Qt.darker(c, 1.55)
        accentSet.dark = c
        accentSet.normal = Qt.lighter(c, 1.12)
        accentSet.light = Qt.lighter(c, 1.3)
        accentSet.lighter = Qt.lighter(c, 1.5)
        accentSet.lightest = Qt.lighter(c, 1.78)
        FluTheme.themeColor = accentSet
        Theme.accent = c
    }

    Component.onCompleted: applyTheme()

    Connections {
        target: settings
        function onChanged() { window.applyTheme() }
    }
    Connections {
        target: app
        function onSystemDarkChanged() {
            if (settings.theme === "auto")
                window.applyTheme()
        }
    }

    Item {
        anchors.fill: parent

        ColumnLayout {
            anchors.fill: parent
            anchors.leftMargin: 26
            anchors.rightMargin: 26
            anchors.topMargin: 20
            anchors.bottomMargin: 20
            spacing: 14

            RowLayout {
                Layout.fillWidth: true
                spacing: 12

                Rectangle {
                    Layout.preferredWidth: 4
                    Layout.preferredHeight: 38
                    radius: 2
                    color: Theme.accent
                }
                ColumnLayout {
                    spacing: 2
                    FluText {
                        text: "Fusion Music Player"
                        font.pixelSize: 20
                        font.weight: Font.Bold
                        color: Theme.textPrimary
                    }
                    FluText {
                        text: "使用前请完整阅读并同意《用户协议》和《隐私声明》"
                        font.pixelSize: 12
                        color: Theme.textSecondary
                    }
                }
                Item { Layout.fillWidth: true }
            }

            Rectangle {
                visible: !legal.available
                Layout.fillWidth: true
                Layout.fillHeight: true
                radius: Theme.radius
                color: Theme.cardBg
                border.width: 1
                border.color: Theme.border

                ColumnLayout {
                    anchors.centerIn: parent
                    width: Math.min(parent.width - 64, 560)
                    spacing: 12

                    FluText {
                        Layout.fillWidth: true
                        text: "无法加载用户协议与隐私声明"
                        font.pixelSize: 16
                        font.weight: Font.DemiBold
                        color: Theme.danger
                        horizontalAlignment: Text.AlignHCenter
                    }
                    FluText {
                        Layout.fillWidth: true
                        text: legal.loadError !== "" ? legal.loadError : "内置协议文件缺失或无效，请重新安装完整版本。"
                        font.pixelSize: 12
                        color: Theme.textSecondary
                        wrapMode: Text.WordWrap
                        horizontalAlignment: Text.AlignHCenter
                    }
                    FluText {
                        Layout.fillWidth: true
                        text: "未同意当前协议前无法使用本软件。"
                        font.pixelSize: 12
                        color: Theme.textTertiary
                        horizontalAlignment: Text.AlignHCenter
                    }
                }
            }

            LegalDocumentPane {
                visible: legal.available
                Layout.fillWidth: true
                Layout.fillHeight: true
            }

            ColumnLayout {
                visible: legal.available
                Layout.fillWidth: true
                spacing: 10

                FluText {
                    Layout.fillWidth: true
                    visible: legal.consentError !== ""
                    text: legal.consentError
                    font.pixelSize: 12
                    color: Theme.danger
                    wrapMode: Text.WordWrap
                }

                RowLayout {
                    Layout.fillWidth: true
                    spacing: 10

                    FluCheckBox {
                        id: agreeCheck
                        objectName: "agreeLegalCheckBox"
                        text: "我已阅读并同意《用户协议》和《隐私声明》"
                        checked: window.agreed
                        clickListener: function () { window.agreed = !window.agreed }
                    }
                    Item { Layout.fillWidth: true }
                    FluButton {
                        objectName: "declineLegalButton"
                        text: "不同意并退出"
                        onClicked: legal.decline()
                    }
                    FluFilledButton {
                        objectName: "acceptLegalButton"
                        text: "同意并继续"
                        enabled: window.agreed && legal.available && !window.accepting
                        onClicked: {
                            window.accepting = true
                            if (!legal.accept())
                                window.accepting = false
                        }
                    }
                }
            }

            RowLayout {
                visible: !legal.available
                Layout.fillWidth: true
                Item { Layout.fillWidth: true }
                FluButton {
                    objectName: "exitLegalButton"
                    text: "退出"
                    onClicked: legal.decline()
                }
            }
        }
    }
}