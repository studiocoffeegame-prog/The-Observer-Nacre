# A fixed, signed-by-context UI path. Input is always treated as literal UTF-8 text.
$ErrorActionPreference = 'Stop'
$kind = [Console]::ReadLine()
$message = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String([Console]::ReadLine()))
if ($message.Length -gt 220) { exit 2 }
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
if ($kind -eq 'BULLETIN') {
    $tray = New-Object System.Windows.Forms.NotifyIcon
    try {
        $tray.Icon = [Drawing.SystemIcons]::Information
        $tray.Text = 'Minecraft - The Observer'
        $tray.Visible = $true
        $tray.ShowBalloonTip(4000, 'The Observer - Nacre', $message, [Windows.Forms.ToolTipIcon]::Info)
        Start-Sleep -Seconds 5
    } finally { $tray.Visible = $false; $tray.Dispose() }
} elseif ($kind -eq 'TERMINAL') {
    $form = New-Object Windows.Forms.Form
    $clock = New-Object Windows.Forms.Timer
    try {
        $form.Text = 'The Observer - Terminal Nacre'
        $form.Size = [Drawing.Size]::new(470,210)
        $form.StartPosition = 'CenterScreen'
        $form.BackColor = [Drawing.Color]::FromArgb(21,32,34)
        $label = New-Object Windows.Forms.Label
        $label.Dock = 'Fill'
        $label.Padding = [Windows.Forms.Padding]::new(16)
        $label.Font = [Drawing.Font]::new('Consolas',12)
        $label.ForeColor = [Drawing.Color]::FromArgb(185,202,166)
        $label.Text = "NACRE  /  RX 03`r`n.........................`r`n" + $message
        $form.Controls.Add($label)
        $clock.Interval = 11000
        $clock.add_Tick({ $clock.Stop(); $form.Close() })
        $form.KeyPreview = $true
        $form.add_KeyDown({ if ($_.KeyCode -in @('Escape','F8')) { $form.Close() } })
        $clock.Start()
        [void]$form.ShowDialog()
    } finally { $clock.Dispose(); $form.Dispose() }
}
