using Atril.Core.Protocol;

namespace Atril.App;

internal sealed class TrayContext : ApplicationContext
{
    private readonly AtrilHost _host;
    private readonly NotifyIcon _icon;
    private readonly SynchronizationContext _ui;
    private readonly IDisposable _subscription;

    public TrayContext(AtrilHost host)
    {
        _host = host;
        _ui = SynchronizationContext.Current ?? new WindowsFormsSynchronizationContext();
        var menu = new ContextMenuStrip();
        menu.Items.Add(Text.TrayExit, null, (_, _) => ExitThread());
        _icon = new NotifyIcon
        {
            Icon = SystemIcons.Application,
            Text = Text.TrayWaitingPowerPoint,
            ContextMenuStrip = menu,
            Visible = true,
        };
        _subscription = host.State.Subscribe(snapshot => _ui.Post(_ => Show(snapshot), null));
        Show(host.State.Current);
    }

    protected override void Dispose(bool disposing)
    {
        if (disposing)
        {
            _subscription.Dispose();
            _icon.Visible = false;
            _icon.ContextMenuStrip?.Dispose();
            _icon.Dispose();
        }

        base.Dispose(disposing);
    }

    private void Show(StateSnapshot snapshot)
    {
        _ = snapshot;
        _icon.Text = Text.TrayWaitingPowerPoint;
    }
}
