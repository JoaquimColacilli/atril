using System.Diagnostics;
using System.Net.NetworkInformation;
using Atril.App.Platform;
using Atril.Core.Protocol;
using Atril.Core.Status;
using Atril.PowerPoint;

namespace Atril.App;

internal sealed class TrayContext : ApplicationContext
{
    private static readonly TimeSpan ProblemCheckPeriod = TimeSpan.FromMinutes(5);
    private static readonly TimeSpan NetworkSettleDelay = TimeSpan.FromSeconds(2);

    private readonly AtrilHost _host;
    private readonly bool _listening;
    private readonly NotifyIcon _icon;
    private readonly SynchronizationContext _ui;
    private readonly IDisposable _subscription;
    private readonly InstanceSignal _signal;
    private readonly System.Windows.Forms.Timer _problemTimer;
    private readonly Dictionary<TrayState, Icon> _icons = [];
    private readonly ToolStripMenuItem _devices;
    private readonly ToolStripMenuItem _autoStart;
    private readonly bool _lightTaskbar;
    private readonly System.Threading.Timer _networkSettle;
    private ConnectWindow? _window;
    private NetworkProblem? _problem;
    private NetworkProfile? _network;
    private HostStatus _status;

    public TrayContext(AtrilHost host, bool listening, bool openWindow)
    {
        ArgumentNullException.ThrowIfNull(host);
        _host = host;
        _listening = listening;
        _ui = SynchronizationContext.Current ?? new WindowsFormsSynchronizationContext();
        _lightTaskbar = TrayIcons.LightTaskbar();

        _devices = new ToolStripMenuItem(Text.TrayDevices);
        _devices.DropDownItems.Add(Text.TrayNoDevices);
        _devices.DropDownOpening += (_, _) => FillDevices();
        _autoStart = new ToolStripMenuItem(Text.TrayAutoStart) { Checked = AutoStart.IsEnabled(), CheckOnClick = true };
        _autoStart.CheckedChanged += (_, _) => ToggleAutoStart();
        var regenerate = new ToolStripMenuItem(Text.TrayRegenerate, null, (_, _) => Regenerate()) { Enabled = host.Presentations is PowerPointPresentationSource };
        var menu = new ContextMenuStrip();
        menu.Items.Add(new ToolStripMenuItem(Text.TrayConnect, null, (_, _) => OpenWindow()));
        menu.Items.Add(_devices);
        menu.Items.Add(_autoStart);
        menu.Items.Add(new ToolStripSeparator());
        menu.Items.Add(regenerate);
        menu.Items.Add(new ToolStripMenuItem(Text.TrayRepair, null, (_, _) => Repair()));
        menu.Items.Add(new ToolStripMenuItem(Text.TrayDiagnose, null, (_, _) => Diagnose()));
        menu.Items.Add(new ToolStripMenuItem(Text.TrayOpenLog, null, (_, _) => OpenLogs()));
        menu.Items.Add(new ToolStripSeparator());
        menu.Items.Add(new ToolStripMenuItem(Text.TrayExit, null, (_, _) => ExitThread()));

        _status = HostStatus.Evaluate(host.State.Current, host.Devices.All.Count, _problem, powerPointHidden: false);
        _icon = new NotifyIcon
        {
            Icon = IconFor(_status.State),
            Text = Text.Tooltip(_status, host.Settings.Port),
            ContextMenuStrip = menu,
            Visible = true,
        };
        _icon.MouseClick += (_, e) =>
        {
            if (e.Button == MouseButtons.Left && _status.State != TrayState.ShowRunning)
            {
                OpenWindow();
            }
        };

        _subscription = host.State.Subscribe(_ => _ui.Post(_ => UpdateStatus(), null));
        _host.Devices.Removed += _ => _ui.Post(_ => UpdateStatus(), null);
        _signal = new InstanceSignal(() => _ui.Post(_ => OpenWindow(), null));
        _problemTimer = new System.Windows.Forms.Timer { Interval = (int)ProblemCheckPeriod.TotalMilliseconds };
        _problemTimer.Tick += (_, _) =>
        {
            if (_status.State != TrayState.ShowRunning)
            {
                CheckProblems();
            }
        };
        _problemTimer.Start();
        _networkSettle = new System.Threading.Timer(_ => OnNetworkSettled(), null, Timeout.Infinite, Timeout.Infinite);
        NetworkChange.NetworkAddressChanged += OnNetworkChanged;
        CheckProblems();
        if (openWindow)
        {
            OpenWindow();
        }
    }

    public void UpdateStatus()
    {
        var diagnostics = (_host.Presentations as PowerPointPresentationSource)?.Diagnostics;
        var snapshot = _host.State.Current;
        _status = HostStatus.Evaluate(snapshot, _host.Devices.All.Count, _problem, diagnostics?.RunningButNotAttachable == true);
        _icon.Icon = IconFor(_status.State);
        _icon.Text = Text.Tooltip(_status, _host.Settings.Port);
        if (_window is { Visible: true })
        {
            _window.Refresh(_status, snapshot, _network);
        }
    }

    protected override void Dispose(bool disposing)
    {
        if (disposing)
        {
            NetworkChange.NetworkAddressChanged -= OnNetworkChanged;
            _networkSettle.Dispose();
            _problemTimer.Dispose();
            _signal.Dispose();
            _subscription.Dispose();
            _icon.Visible = false;
            _icon.ContextMenuStrip?.Dispose();
            _icon.Dispose();
            _window?.Dispose();
            foreach (var icon in _icons.Values)
            {
                icon.Dispose();
            }
        }

        base.Dispose(disposing);
    }

    private Icon IconFor(TrayState state)
    {
        if (!_icons.TryGetValue(state, out var icon))
        {
            icon = TrayIcons.Create(state, SystemInformation.SmallIconSize.Width, _lightTaskbar);
            _icons[state] = icon;
        }

        return icon;
    }

    private void OpenWindow()
    {
        _window ??= new ConnectWindow(_host, Fix);
        _window.Refresh(_status, _host.State.Current, _network);
        _window.Present(quiet: _status.State == TrayState.ShowRunning);
    }

    private void Fix(NetworkProblem problem)
    {
        if (problem == NetworkProblem.PublicNetwork)
        {
            FirstRun.OpenNetworkSettings();
            return;
        }

        _ = Task.Run(() => Firewall.CreateRule(_host.Settings.Port)).ContinueWith(_ => _ui.Post(_ => CheckProblems(), null), TaskScheduler.Default);
    }

    private void OnNetworkChanged(object? sender, EventArgs e) => _networkSettle.Change(NetworkSettleDelay, Timeout.InfiniteTimeSpan);

    private void OnNetworkSettled()
    {
        if (_listening)
        {
            _host.Advertise();
        }

        _ui.Post(
            _ =>
            {
                if (_status.State != TrayState.ShowRunning)
                {
                    CheckProblems();
                }
            },
            null);
    }

    private void CheckProblems(Action<NetworkProblem?>? then = null) =>
        _ = Task.Run(() => HostProblems.Detect(_listening)).ContinueWith(
            task =>
            {
                var check = task.IsCompletedSuccessfully ? task.Result : new HostCheck(_problem, _network);
                _ui.Post(
                    _ =>
                    {
                        _problem = check.Problem;
                        _network = check.Network;
                        UpdateStatus();
                        then?.Invoke(check.Problem);
                    },
                    null);
            },
            TaskScheduler.Default);

    private void FillDevices()
    {
        _devices.DropDownItems.Clear();
        var devices = _host.Devices.All;
        if (devices.Count == 0)
        {
            _devices.DropDownItems.Add(new ToolStripMenuItem(Text.TrayNoDevices) { Enabled = false });
            return;
        }

        foreach (var device in devices)
        {
            var id = device.Id;
            _devices.DropDownItems.Add(new ToolStripMenuItem(Text.TrayUnpairDevice(device.Name), null, (_, _) => _host.Devices.Remove(id)));
        }
    }

    private void ToggleAutoStart()
    {
        if (_autoStart.Checked)
        {
            AutoStart.Enable();
        }
        else
        {
            AutoStart.Disable();
        }
    }

    private void Regenerate()
    {
        if (_host.Presentations is PowerPointPresentationSource powerPoint)
        {
            powerPoint.Regenerate();
        }
    }

    private void Repair() =>
        _ = Task.Run(() => Firewall.RecreateRule(_host.Settings.Port)).ContinueWith(
            _ => _ui.Post(
                _ => CheckProblems(problem =>
                {
                    var message = problem is null ? Text.RepairOk : Text.Tooltip(_status, _host.Settings.Port);
                    _icon.ShowBalloonTip(5_000, Text.AppName, message, problem is null ? ToolTipIcon.Info : ToolTipIcon.Warning);
                }),
                null),
            TaskScheduler.Default);

    private void Diagnose()
    {
        var snapshot = _host.State.Current;
        var diagnostics = (_host.Presentations as PowerPointPresentationSource)?.Diagnostics;
        _ = Task.Run(async () =>
        {
            var report = await DiagnosticReport.BuildAsync(_host.Settings, snapshot, diagnostics, _listening, _host.Discovery.Available).ConfigureAwait(false);
            var path = AppPaths.Timestamped("diagnose");
            Directory.CreateDirectory(AppPaths.Logs);
            await File.WriteAllTextAsync(path, report).ConfigureAwait(false);
            Open(path);
        });
    }

    private static void OpenLogs()
    {
        Directory.CreateDirectory(AppPaths.Logs);
        Open(AppPaths.Logs);
    }

    private static void Open(string path)
    {
        using var process = Process.Start(new ProcessStartInfo(path) { UseShellExecute = true });
    }
}
