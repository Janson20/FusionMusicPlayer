import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import FluentUI
import ".."
import "../components"

/*!
    网易云登录窗口：扫码 / 手机验证码 / 手机密码 / 粘贴 Cookie，
    以及把已登录凭据通过一次性二维码交给手机。
*/
AppWindow {
    id: window

    // 窗口是固定尺寸的，但屏幕比它还小时照样得让位，否则确认按钮会被顶出屏幕
    title: "登录网易云音乐"
    wantWidth: 720
    wantHeight: 520
    wantMinWidth: 700
    wantMinHeight: 480
    showMaximize: false
    fixSize: true

    property int method: 0   // 0 扫码 / 1 手机 / 2 Cookie
    property string phone: ""
    property string secret: ""
    property bool usePassword: false
    // 已登录时展示「手机扫码登录」面板，而不是账号概览
    property bool transferMode: false

    function startTransfer() {
        if (!account.loggedIn) {
            transferMode = false
            return
        }
        transferMode = true
        account.startTransferLogin()
    }

    // 打开时自动开始扫码（已经登录就不用）
    onOpened: {
        if (!account.loggedIn) {
            transferMode = false
            account.startQrLogin()
        } else if (transferMode) {
            account.startTransferLogin()
        }
    }

    onVisibleChanged: {
        if (!visible) {
            transferMode = false
            account.cancelQrLogin()
            account.cancelTransferLogin()
            account.cancelBrowserLogin()
        }
    }

    // 登录成功后自动关闭；退出登录时收起传输面板
    Connections {
        target: account
        function onLoggedInChanged() {
            if (account.loggedIn) {
                Qt.callLater(function () { window.visible = false })
            } else {
                window.transferMode = false
            }
        }
    }

    Item {
        anchors.fill: parent

        // ── 左侧：品牌区 ────────────────────────────────────
        Rectangle {
            id: brandPanel
            anchors {
                left: parent.left
                top: parent.top
                bottom: parent.bottom
            }
            width: 268

            gradient: Gradient {
                orientation: Gradient.Vertical
                GradientStop { position: 0.0; color: Theme.accent }
                GradientStop { position: 1.0; color: Theme.accentGradientEnd }
            }

            ColumnLayout {
                anchors.fill: parent
                anchors.margins: 28
                spacing: 14

                FluIcon {
                    Layout.alignment: Qt.AlignLeft
                    iconSource: FluentIcons.MusicNote
                    iconSize: 40
                    iconColor: "#FFFFFF"
                }

                FluText {
                    Layout.fillWidth: true
                    text: "Fusion Music Player"
                    font.pixelSize: 19
                    font.weight: Font.Bold
                    color: "#FFFFFF"
                    wrapMode: Text.WordWrap
                }

                FluText {
                    Layout.fillWidth: true
                    text: "登录网易云音乐账号"
                    font.pixelSize: 13
                    color: Qt.rgba(1, 1, 1, 0.85)
                }

                Item { Layout.preferredHeight: 8 }

                Repeater {
                    model: [
                        "解锁无损 / Hi-Res 音质",
                        "同步「我喜欢的音乐」与自建歌单",
                        "获取官方翻译歌词与罗马音",
                        "每日推荐与个性化歌单"
                    ]
                    delegate: RowLayout {
                        required property string modelData
                        Layout.fillWidth: true
                        spacing: 8
                        FluIcon {
                            Layout.alignment: Qt.AlignTop
                            iconSource: FluentIcons.CheckMark
                            iconSize: 12
                            iconColor: Qt.rgba(1, 1, 1, 0.9)
                        }
                        FluText {
                            Layout.fillWidth: true
                            text: modelData
                            font.pixelSize: 12
                            color: Qt.rgba(1, 1, 1, 0.88)
                            wrapMode: Text.WordWrap
                        }
                    }
                }

                Item { Layout.fillHeight: true }

                Rectangle {
                    Layout.fillWidth: true
                    Layout.preferredHeight: 1
                    color: Qt.rgba(1, 1, 1, 0.25)
                }
                FluText {
                    Layout.fillWidth: true
                    text: "凭据以 AES-256-GCM 加密保存在程序目录，不会上传到任何第三方。"
                    font.pixelSize: 10
                    color: Qt.rgba(1, 1, 1, 0.7)
                    wrapMode: Text.WordWrap
                }
            }
        }

        // ── 右侧：登录方式 ──────────────────────────────────
        ColumnLayout {
            anchors {
                left: brandPanel.right
                right: parent.right
                top: parent.top
                bottom: parent.bottom
                margins: 24
            }
            spacing: 16

            // 已登录 → 手机扫码登录
            ColumnLayout {
                Layout.fillWidth: true
                Layout.fillHeight: true
                visible: account.loggedIn && window.transferMode
                spacing: 8

                RowLayout {
                    Layout.fillWidth: true
                    FluButton {
                        text: "返回账号"
                        onClicked: {
                            window.transferMode = false
                            account.cancelTransferLogin()
                        }
                    }
                    Item { Layout.fillWidth: true }
                }

                FluText {
                    Layout.fillWidth: true
                    text: "手机扫码登录"
                    font.pixelSize: 17
                    font.weight: Font.DemiBold
                    color: Theme.textPrimary
                }
                FluText {
                    Layout.fillWidth: true
                    text: "把当前网易云登录状态交给手机，不需要在手机上再输密码。"
                    font.pixelSize: 11
                    color: Theme.textTertiary
                    wrapMode: Text.WordWrap
                }

                Rectangle {
                    Layout.alignment: Qt.AlignHCenter
                    Layout.topMargin: 4
                    width: 212
                    height: 212
                    radius: Theme.radius
                    color: "#FFFFFF"
                    border.width: 1
                    border.color: Theme.border

                    Image {
                        anchors.centerIn: parent
                        width: 196
                        height: 196
                        source: account.transferQrImage
                        visible: account.transferQrImage !== ""
                        fillMode: Image.PreserveAspectFit
                        cache: false
                        sourceSize.width: 392
                        sourceSize.height: 392
                    }
                    FluProgressRing {
                        anchors.centerIn: parent
                        width: 32
                        height: 32
                        strokeWidth: 4
                        visible: account.transferActive && account.transferQrImage === ""
                    }
                    FluIcon {
                        anchors.centerIn: parent
                        visible: !account.transferActive
                                  && account.transferQrImage === ""
                                  && account.transferStatus.indexOf("已发送") >= 0
                        iconSource: FluentIcons.CheckMark
                        iconSize: 42
                        iconColor: Theme.accent
                    }
                }

                FluText {
                    Layout.alignment: Qt.AlignHCenter
                    Layout.fillWidth: true
                    text: account.transferStatus
                    font.pixelSize: 12
                    color: account.transferStatus.indexOf("失败") >= 0
                        ? Theme.danger : Theme.textSecondary
                    horizontalAlignment: Text.AlignHCenter
                    wrapMode: Text.WordWrap
                }
                FluText {
                    Layout.alignment: Qt.AlignHCenter
                    visible: account.transferActive && account.transferSeconds > 0
                    text: "剩余 " + account.transferSeconds + " 秒 · " + account.transferAddress
                    font.pixelSize: 11
                    color: Theme.textTertiary
                }
                FluText {
                    Layout.alignment: Qt.AlignHCenter
                    Layout.fillWidth: true
                    Layout.maximumWidth: 360
                    text: "手机与电脑连接同一 Wi-Fi，打开 Fusion Music Player 的「网易云账号」页，点「从电脑扫码」。"
                    font.pixelSize: 11
                    color: Theme.textTertiary
                    horizontalAlignment: Text.AlignHCenter
                    wrapMode: Text.WordWrap
                }

                RowLayout {
                    Layout.alignment: Qt.AlignHCenter
                    spacing: 8
                    FluButton {
                        text: account.transferActive ? "刷新二维码" : "重新生成"
                        onClicked: account.startTransferLogin()
                    }
                    FluButton {
                        text: "换一个地址"
                        visible: account.transferAddresses.length > 1
                        onClicked: account.cycleTransferAddress()
                    }
                    FluButton {
                        text: "取消"
                        onClicked: {
                            window.transferMode = false
                            account.cancelTransferLogin()
                        }
                    }
                }

                FluText {
                    Layout.alignment: Qt.AlignHCenter
                    Layout.fillWidth: true
                    Layout.maximumWidth: 360
                    text: "二维码包含一次性登录凭据，180 秒内有效且只能使用一次，请勿截图或转发。"
                    font.pixelSize: 10
                    color: Theme.textTertiary
                    horizontalAlignment: Text.AlignHCenter
                    wrapMode: Text.WordWrap
                }
            }

            // 已登录态
            ColumnLayout {
                Layout.fillWidth: true
                Layout.fillHeight: true
                visible: account.loggedIn && !window.transferMode
                spacing: 14

                Item { Layout.fillHeight: true }

                Rectangle {
                    Layout.alignment: Qt.AlignHCenter
                    Layout.preferredWidth: 76
                    Layout.preferredHeight: 76
                    radius: 38
                    color: Theme.accentSoft
                    clip: true
                    Image {
                        anchors.fill: parent
                        source: account.avatar
                        visible: account.avatar !== ""
                        fillMode: Image.PreserveAspectCrop
                        sourceSize.width: 160
                        sourceSize.height: 160
                    }
                    FluIcon {
                        anchors.centerIn: parent
                        visible: account.avatar === ""
                        iconSource: FluentIcons.Accounts
                        iconSize: 32
                        iconColor: Theme.accent
                    }
                }

                FluText {
                    Layout.alignment: Qt.AlignHCenter
                    text: "已登录：" + (account.nickname || "网易云用户")
                    font.pixelSize: 15
                    font.weight: Font.DemiBold
                    color: Theme.textPrimary
                }
                FluText {
                    Layout.alignment: Qt.AlignHCenter
                    text: account.vipLabel
                    font.pixelSize: 12
                    color: Theme.accent
                }

                RowLayout {
                    Layout.alignment: Qt.AlignHCenter
                    spacing: 8
                    FluButton {
                        text: "手机扫码登录"
                        onClicked: window.startTransfer()
                    }
                    FluButton {
                        text: "刷新账号信息"
                        onClicked: account.refresh()
                    }
                    FluButton {
                        text: "退出登录"
                        onClicked: account.logout()
                    }
                }

                Item { Layout.fillHeight: true }
            }

            // 未登录态
            ColumnLayout {
                Layout.fillWidth: true
                Layout.fillHeight: true
                visible: !account.loggedIn
                spacing: 14

                RowLayout {
                    Layout.fillWidth: true
                    Layout.alignment: Qt.AlignHCenter
                    spacing: 6

                    Repeater {
                        model: ["扫码登录", "手机号", "Cookie"]
                        delegate: Rectangle {
                            required property string modelData
                            required property int index
                            width: Math.max(84, labelText.implicitWidth + 28)
                            height: 32
                            radius: 16
                            color: window.method === index
                                ? Theme.accent
                                : (methodMouse.containsMouse ? Theme.accentSoft
                                   : (Theme.chipBg))
                            Behavior on color { ColorAnimation { duration: Theme.durationFast } }

                            FluText {
                                id: labelText
                                anchors.centerIn: parent
                                text: modelData
                                font.pixelSize: 12
                                font.weight: window.method === index ? Font.DemiBold : Font.Normal
                                color: window.method === index ? Theme.accentText : Theme.textSecondary
                            }

                            MouseArea {
                                id: methodMouse
                                anchors.fill: parent
                                hoverEnabled: true
                                cursorShape: Qt.PointingHandCursor
                                onClicked: {
                                    window.method = index
                                    if (index === 0)
                                        account.startQrLogin()
                                    else
                                        account.cancelQrLogin()
                                }
                            }
                        }
                    }

                    Item { Layout.fillWidth: true }
                }

                // ── 扫码 ────────────────────────────────────
                ColumnLayout {
                    Layout.fillWidth: true
                    Layout.fillHeight: true
                    visible: window.method === 0
                    spacing: 12

                    Item { Layout.fillHeight: true }

                    Rectangle {
                        Layout.alignment: Qt.AlignHCenter
                        width: 204
                        height: 204
                        radius: Theme.radius
                        color: "#FFFFFF"
                        border.width: 1
                        border.color: Theme.border

                        Image {
                            anchors.centerIn: parent
                            width: 188
                            height: 188
                            source: account.qrImage
                            visible: account.qrImage !== ""
                            fillMode: Image.PreserveAspectFit
                            cache: false
                            sourceSize.width: 376
                            sourceSize.height: 376
                        }

                        FluProgressRing {
                            anchors.centerIn: parent
                            width: 34
                            height: 34
                            strokeWidth: 4
                            visible: account.qrImage === ""
                        }
                    }

                    FluText {
                        Layout.alignment: Qt.AlignHCenter
                        Layout.fillWidth: true
                        text: account.status
                        font.pixelSize: 12
                        color: Theme.textSecondary
                        horizontalAlignment: Text.AlignHCenter
                        wrapMode: Text.WordWrap
                    }

                    FluButton {
                        Layout.alignment: Qt.AlignHCenter
                        text: "刷新二维码"
                        disabled: account.busy && account.qrImage !== ""
                        onClicked: account.startQrLogin()
                    }

                    Item { Layout.fillHeight: true }
                }

                // ── 手机号 ──────────────────────────────────
                ColumnLayout {
                    Layout.fillWidth: true
                    Layout.fillHeight: true
                    visible: window.method === 1
                    spacing: 12

                    Item { Layout.fillHeight: true }

                    RowLayout {
                        Layout.alignment: Qt.AlignHCenter
                        spacing: 8
                        FluTextBox {
                            id: phoneBox
                            Layout.preferredWidth: 220
                            placeholderText: "手机号"
                            onTextChanged: window.phone = text
                        }
                        FluButton {
                            text: "发送验证码"
                            disabled: account.busy
                            onClicked: account.sendCaptcha(phoneBox.text, "86")
                        }
                    }

                    FluTextBox {
                        id: secretBox
                        Layout.alignment: Qt.AlignHCenter
                        Layout.preferredWidth: 320
                        placeholderText: window.usePassword ? "密码" : "短信验证码"
                        onTextChanged: window.secret = text
                    }

                    RowLayout {
                        Layout.alignment: Qt.AlignHCenter
                        spacing: 8
                        FluCheckBox {
                            text: "使用密码登录"
                            checked: window.usePassword
                            clickListener: function () { window.usePassword = !window.usePassword }
                        }
                    }

                    FluFilledButton {
                        Layout.alignment: Qt.AlignHCenter
                        Layout.preferredWidth: 320
                        text: account.busy ? "登录中…" : "登录"
                        disabled: account.busy
                        onClicked: account.loginWithPhone(phoneBox.text, secretBox.text, "86",
                                                          window.usePassword)
                    }

                    FluText {
                        Layout.alignment: Qt.AlignHCenter
                        Layout.fillWidth: true
                        Layout.maximumWidth: 360
                        text: window.usePassword
                            ? "网易已逐步下线密码登录，建议改用浏览器登录或短信验证码。"
                            : "验证码由网易云官方短信下发；若提示安全风险，请改用浏览器登录。"
                        font.pixelSize: 11
                        color: Theme.textTertiary
                        horizontalAlignment: Text.AlignHCenter
                        wrapMode: Text.WordWrap
                    }

                    FluButton {
                        Layout.alignment: Qt.AlignHCenter
                        Layout.preferredWidth: 320
                        text: "在浏览器中登录（推荐）"
                        disabled: account.busy
                        onClicked: account.openBrowserLogin()
                    }

                    FluText {
                        Layout.alignment: Qt.AlignHCenter
                        Layout.fillWidth: true
                        Layout.maximumWidth: 360
                        text: "会用 Edge / Chrome 打开网易云官方登录页，完成短信或扫码后自动读取 Cookie。"
                        font.pixelSize: 11
                        color: Theme.textTertiary
                        horizontalAlignment: Text.AlignHCenter
                        wrapMode: Text.WordWrap
                    }

                    Item { Layout.fillHeight: true }
                }

                // ── Cookie ──────────────────────────────────
                ColumnLayout {
                    Layout.fillWidth: true
                    Layout.fillHeight: true
                    visible: window.method === 2
                    spacing: 12

                    Item { Layout.fillHeight: true }

                    FluText {
                        Layout.alignment: Qt.AlignHCenter
                        Layout.fillWidth: true
                        Layout.maximumWidth: 400
                        text: "粘贴从浏览器或其它工具获取的网易云 Cookie（至少包含 MUSIC_U）"
                        font.pixelSize: 11
                        color: Theme.textTertiary
                        horizontalAlignment: Text.AlignHCenter
                        wrapMode: Text.WordWrap
                    }

                    FluMultilineTextBox {
                        id: cookieBox
                        Layout.alignment: Qt.AlignHCenter
                        Layout.preferredWidth: 400
                        Layout.preferredHeight: 110
                        placeholderText: "MUSIC_U=...; __csrf=..."
                    }

                    FluFilledButton {
                        Layout.alignment: Qt.AlignHCenter
                        Layout.preferredWidth: 400
                        text: "验证并登录"
                        disabled: account.busy
                        onClicked: account.loginWithCookie(cookieBox.text)
                    }

                    Item { Layout.fillHeight: true }
                }

                FluText {
                    Layout.fillWidth: true
                    visible: window.method !== 0
                    text: account.status
                    font.pixelSize: 11
                    color: Theme.accent
                    horizontalAlignment: Text.AlignHCenter
                    wrapMode: Text.WordWrap
                }
            }
        }
    }
}
