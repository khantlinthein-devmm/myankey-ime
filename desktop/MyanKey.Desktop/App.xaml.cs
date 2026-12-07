using System.Drawing;
using System.Windows;
using MyanKey.Core;
using MyanKey.Desktop.Services;
using MyanKey.Desktop.UI;
using WinForms = System.Windows.Forms;

namespace MyanKey.Desktop;

public partial class App : System.Windows.Application
{
    private LearningStore? _store;
    private KeyboardHookService? _hook;
    private CandidatePopupWindow? _popup;
    private DesktopKeyboardWindow? _desktopKeyboard;
    private MainWindow? _mainWindow;
    private WinForms.NotifyIcon? _trayIcon;

    protected override void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);

        _store = new LearningStore();
        _hook = new KeyboardHookService(_store);
        _popup = new CandidatePopupWindow();
        _desktopKeyboard = new DesktopKeyboardWindow(_hook);
        _mainWindow = new MainWindow(_hook, _store, _desktopKeyboard);

        _popup.CandidateClicked += idx => _hook.CommitCandidateAt(idx, appendSpace: true);

        _hook.CandidatesUpdated += (raw, candidates) =>
        {
            _popup.UpdateCandidates(raw, candidates);
        };

        _hook.ModeChanged += mode =>
        {
            _mainWindow.SyncMode(mode);
            _desktopKeyboard.RefreshMode(mode);
            if (_trayIcon != null)
            {
                _trayIcon.Text = $"MyanKey Desktop ({mode})";
            }
        };

        _hook.KeyPressedVisual += keyId =>
        {
            if (_desktopKeyboard.IsVisible)
            {
                _desktopKeyboard.FlashKey(keyId);
            }
        };

        _hook.ZawgyiClipboardHotkey += ConvertClipboardZawgyiToUnicode;
        _desktopKeyboard.ConvertClipboardRequested += ConvertClipboardZawgyiToUnicode;
        _desktopKeyboard.OpenSettingsRequested += ShowMainWindow;

        SetupTrayIcon();
        _hook.Start();

        _mainWindow.Show();
    }

    private void SetupTrayIcon()
    {
        Icon? appIcon = null;
        try
        {
            var streamInfo = GetResourceStream(new Uri("pack://application:,,,/Assets/myankey.ico"));
            if (streamInfo != null)
            {
                appIcon = new Icon(streamInfo.Stream);
            }
        }
        catch
        {
        }

        var menu = new WinForms.ContextMenuStrip();
        menu.Items.Add("Myanglish (Phonetic)", null, (_, _) => _hook?.SetMode(KeyboardMode.Myanglish));
        menu.Items.Add("Myanmar (Unicode)", null, (_, _) => _hook?.SetMode(KeyboardMode.MyanmarUnicode));
        menu.Items.Add("English (Passthrough)", null, (_, _) => _hook?.SetMode(KeyboardMode.English));
        menu.Items.Add(new WinForms.ToolStripSeparator());
        menu.Items.Add("Show Desktop Keyboard Layout", null, (_, _) => ToggleDesktopKeyboard());
        menu.Items.Add("Convert Clipboard Zawgyi → Unicode", null, (_, _) => ConvertClipboardZawgyiToUnicode());
        menu.Items.Add("Settings & Shortcuts", null, (_, _) => ShowMainWindow());
        menu.Items.Add(new WinForms.ToolStripSeparator());
        menu.Items.Add("Exit MyanKey", null, (_, _) => ExitApp());

        _trayIcon = new WinForms.NotifyIcon
        {
            Icon = appIcon ?? SystemIcons.Application,
            Text = "MyanKey Desktop (Myanglish)",
            Visible = true,
            ContextMenuStrip = menu
        };
        _trayIcon.DoubleClick += (_, _) => ShowMainWindow();
    }

    private void ShowMainWindow()
    {
        if (_mainWindow == null) return;
        _mainWindow.Show();
        _mainWindow.WindowState = WindowState.Normal;
        _mainWindow.Activate();
    }

    private void ToggleDesktopKeyboard()
    {
        if (_desktopKeyboard == null) return;
        if (_desktopKeyboard.IsVisible) _desktopKeyboard.Hide();
        else _desktopKeyboard.Show();
    }

    private void ConvertClipboardZawgyiToUnicode()
    {
        try
        {
            if (!System.Windows.Clipboard.ContainsText()) return;
            var text = System.Windows.Clipboard.GetText();
            var converted = ZawgyiConverter.Zg2Uni(text);
            System.Windows.Clipboard.SetText(converted);
            _trayIcon?.ShowBalloonTip(2000, "MyanKey", "Converted clipboard Zawgyi → Unicode!", WinForms.ToolTipIcon.Info);
        }
        catch
        {
        }
    }

    private void ExitApp()
    {
        _hook?.Dispose();
        if (_trayIcon != null)
        {
            _trayIcon.Visible = false;
            _trayIcon.Dispose();
        }
        if (_mainWindow != null)
        {
            _mainWindow.AllowClose = true;
            _mainWindow.Close();
        }
        _desktopKeyboard?.Close();
        _popup?.Close();
        Shutdown();
    }

    protected override void OnExit(ExitEventArgs e)
    {
        _hook?.Dispose();
        _trayIcon?.Dispose();
        base.OnExit(e);
    }
}
