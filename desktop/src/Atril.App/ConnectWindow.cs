using System.Drawing.Drawing2D;
using Atril.Core.Network;
using Atril.Core.Pairing;
using Atril.Core.Protocol;
using Atril.Core.Status;
using Atril.App.Platform;
using QRCoder;
using Copy = Atril.App.Text;

namespace Atril.App;

internal sealed class ConnectWindow : Form
{
    private const int ContentWidth = 372;
    private const int QrSize = 240;
    private static readonly Color Surface = Color.FromArgb(0xF4, 0xF4, 0xF5);
    private static readonly Color Border = Color.FromArgb(0xE4, 0xE4, 0xE7);
    private static readonly Color Ink = Color.FromArgb(0x18, 0x18, 0x1B);
    private static readonly Color Secondary = Color.FromArgb(0x52, 0x52, 0x5B);
    private static readonly Color Brand = Color.FromArgb(0x92, 0x40, 0x0E);
    private static readonly Color LiveColor = Color.FromArgb(0x04, 0x78, 0x57);
    private static readonly Color WarningColor = Color.FromArgb(0xB4, 0x53, 0x09);
    private static readonly Color DangerColor = Color.FromArgb(0xB9, 0x1C, 0x1C);

    private readonly AtrilHost _host;
    private readonly Label _body;
    private readonly RadioButton _forIpad;
    private readonly Action<NetworkProblem> _fix;
    private readonly TableLayoutPanel _pairing;
    private readonly TableLayoutPanel _problem;
    private readonly PictureBox _qr;
    private readonly Label _code;
    private readonly LinkLabel _expiry;
    private readonly Label _problemText;
    private readonly Button _fixButton;
    private readonly Label _network;
    private readonly Label _discovery;
    private readonly Label _powerPoint;
    private readonly ProgressStrip _progress;
    private readonly Label _images;
    private readonly Label _missing;
    private readonly Label _devices;
    private readonly TableLayoutPanel _deviceList;
    private string _deviceKey = string.Empty;
    private readonly System.Windows.Forms.Timer _clock;
    private PairingCode? _shown;
    private NetworkProblem? _currentProblem;
    private bool _quiet;

    public ConnectWindow(AtrilHost host, Action<NetworkProblem> fix)
    {
        _host = host;
        _fix = fix;
        AutoScaleMode = AutoScaleMode.Dpi;
        AutoScaleDimensions = new SizeF(96f, 96f);
        Text = Copy.ConnectWindowTitle;
        Icon = Environment.ProcessPath is { } path ? Icon.ExtractAssociatedIcon(path) : null;
        FormBorderStyle = FormBorderStyle.FixedSingle;
        MaximizeBox = false;
        StartPosition = FormStartPosition.Manual;
        BackColor = Color.White;
        ForeColor = Ink;
        Font = Fonts.Ui(10f);
        AutoSize = true;
        AutoSizeMode = AutoSizeMode.GrowAndShrink;

        var root = Column();
        root.Padding = new Padding(24, 20, 24, 16);
        root.Controls.Add(Label(Copy.ConnectTitle, Fonts.Ui(15f, FontStyle.Bold), Ink, new Padding(0, 0, 0, 6)));
        _body = Label(Copy.ConnectBodyWeb, Font, Secondary, new Padding(0, 0, 0, 10));
        root.Controls.Add(_body);
        _forIpad = Choice(Copy.ConnectForIpad, selected: true);
        var choices = new FlowLayoutPanel { AutoSize = true, WrapContents = false, Margin = new Padding(0, 0, 0, 12) };
        choices.Controls.Add(_forIpad);
        choices.Controls.Add(Choice(Copy.ConnectForAndroid, selected: false));
        root.Controls.Add(choices);

        _qr = new PictureBox { Size = new Size(QrSize, QrSize), Anchor = AnchorStyles.Top, Margin = new Padding(0, 0, 0, 8) };
        _code = Label(string.Empty, Fonts.Mono(26f), Ink, new Padding(0));
        _code.Anchor = AnchorStyles.Top;
        _expiry = new LinkLabel
        {
            AutoSize = true,
            Anchor = AnchorStyles.Top,
            ForeColor = Secondary,
            LinkColor = Brand,
            ActiveLinkColor = Brand,
            LinkBehavior = LinkBehavior.HoverUnderline,
            Margin = new Padding(0, 0, 0, 12),
        };
        _expiry.LinkClicked += (_, _) => Renew();
        _pairing = Column();
        _pairing.MinimumSize = new Size(ContentWidth, 0);
        _pairing.Controls.Add(_qr);
        _pairing.Controls.Add(_code);
        _pairing.Controls.Add(_expiry);
        root.Controls.Add(_pairing);

        _problemText = Label(string.Empty, Fonts.Ui(11f), Ink, new Padding(0, 0, 0, 12));
        _fixButton = new Button
        {
            AutoSize = true,
            FlatStyle = FlatStyle.Flat,
            BackColor = Brand,
            ForeColor = Color.White,
            Font = Fonts.Ui(10f, FontStyle.Bold),
            Padding = new Padding(12, 6, 12, 6),
            Margin = new Padding(0, 0, 0, 16),
        };
        _fixButton.FlatAppearance.BorderSize = 0;
        _fixButton.Click += (_, _) =>
        {
            if (_currentProblem is { } problem)
            {
                _fix(problem);
            }
        };
        _problem = Column();
        _problem.Controls.Add(Label(Copy.ConnectProblemTitle, Fonts.Ui(12f, FontStyle.Bold), DangerColor, new Padding(0, 0, 0, 6)));
        _problem.Controls.Add(_problemText);
        _problem.Controls.Add(_fixButton);
        _problem.Visible = false;
        root.Controls.Add(_problem);

        _network = Label(string.Empty, Font, Secondary, new Padding(0, 0, 0, 12));
        root.Controls.Add(_network);
        _discovery = Label(Copy.ConnectDiscoveryUnavailable, Fonts.Ui(9.5f), WarningColor, new Padding(0, 0, 0, 12));
        root.Controls.Add(_discovery);
        root.Controls.Add(Separator());
        _powerPoint = Label(string.Empty, Font, Ink, new Padding(0, 12, 0, 8));
        root.Controls.Add(_powerPoint);
        _progress = new ProgressStrip { Size = new Size(ContentWidth, 6), Margin = new Padding(0, 0, 0, 6) };
        root.Controls.Add(_progress);
        _images = Label(string.Empty, Fonts.Ui(9.5f), Secondary, new Padding(0, 0, 0, 4));
        root.Controls.Add(_images);
        _missing = Label(string.Empty, Fonts.Ui(9.5f, FontStyle.Bold), WarningColor, new Padding(0, 0, 0, 4));
        root.Controls.Add(_missing);
        root.Controls.Add(Separator());
        _devices = Label(string.Empty, Font, Ink, new Padding(0, 12, 0, 8));
        root.Controls.Add(_devices);
        _deviceList = Column();
        _deviceList.Margin = new Padding(0, 0, 0, 8);
        root.Controls.Add(_deviceList);
        var version = Label(Copy.ConnectVersion(_host.State.Current.Host.Version), Fonts.Ui(9f), Secondary, new Padding(0));
        version.Anchor = AnchorStyles.Right;
        root.Controls.Add(version);
        Controls.Add(root);

        _clock = new System.Windows.Forms.Timer { Interval = 1_000 };
        _clock.Tick += (_, _) => UpdateExpiry();
    }

    protected override bool ShowWithoutActivation => _quiet;

    public void Present(bool quiet)
    {
        _quiet = quiet;
        if (_host.Pairing.Current is null)
        {
            _host.Pairing.Issue();
        }

        UpdatePairing();
        var area = Screen.PrimaryScreen?.WorkingArea ?? new Rectangle(0, 0, 1280, 800);
        PerformLayout();
        Location = new Point(area.Right - Width - 12, area.Bottom - Height - 12);
        _clock.Start();
        if (Visible)
        {
            if (!quiet)
            {
                Activate();
            }
        }
        else
        {
            Show();
        }
    }

    public void Refresh(HostStatus status, StateSnapshot snapshot, NetworkProfile? network)
    {
        ArgumentNullException.ThrowIfNull(status);
        ArgumentNullException.ThrowIfNull(snapshot);
        _currentProblem = status.Problem;
        _pairing.Visible = status.Problem is null;
        _problem.Visible = status.Problem is not null;
        if (status.Problem is { } problem)
        {
            _problemText.Text = Copy.ConnectProblem(problem, _host.Settings.Port);
            _fixButton.Text = Copy.ConnectFixFirewall;
            _fixButton.Visible = problem == NetworkProblem.FirewallMissing;
        }

        var addresses = LocalAddresses.PrivateIPv4();
        if (addresses.Count == 0)
        {
            _network.Text = Copy.ConnectNoNetwork;
        }
        else
        {
            _network.Text = Copy.ConnectNetwork(network?.Name ?? "-", addresses[0].ToString());
        }

        var presentation = snapshot.Presentation;
        if (snapshot.PowerPoint == PowerPointStatus.NotRunning || presentation is null)
        {
            _powerPoint.Text = status.PowerPointHidden ? Copy.ConnectPowerPointHidden : Copy.ConnectPowerPointClosed;
            _progress.Visible = false;
            _images.Visible = false;
            _missing.Visible = false;
        }
        else
        {
            _powerPoint.Text = Copy.ConnectPowerPoint(presentation.Title);
            _progress.Visible = true;
            _progress.Set(presentation.ImagesReady, presentation.SlideCount, presentation.ImagesReady >= presentation.SlideCount ? LiveColor : Brand);
            _images.Visible = true;
            _images.Text = Copy.ConnectImages(presentation.ImagesReady, presentation.SlideCount);
            _missing.Visible = status.MissingImages > 0 && status.State != TrayState.ShowRunning;
            _missing.Text = Copy.ConnectMissingImages(status.MissingImages);
        }

        _discovery.Visible = !_host.Discovery.Available;
        _devices.Text = Copy.ConnectDevices(status.Devices);
        FillDevices();
        UpdatePairing();
    }

    protected override void OnFormClosing(FormClosingEventArgs e)
    {
        ArgumentNullException.ThrowIfNull(e);
        if (e.CloseReason == CloseReason.UserClosing)
        {
            e.Cancel = true;
            _clock.Stop();
            Hide();
            return;
        }

        base.OnFormClosing(e);
    }

    protected override void Dispose(bool disposing)
    {
        if (disposing)
        {
            _clock.Dispose();
            _qr.Image?.Dispose();
        }

        base.Dispose(disposing);
    }

    private void Renew()
    {
        _host.Pairing.Issue();
        UpdatePairing();
    }

    private void UpdatePairing()
    {
        var current = _host.Pairing.Current;
        if (current is not null && current != _shown)
        {
            _shown = current;
            var addresses = LocalAddresses.PrivateIPv4();
            var link = _forIpad.Checked && addresses.Count > 0
                ? WebPairingLink.Build(addresses[0], _host.Settings.Port, current.Value, WebPairingLink.MdnsHost(System.Net.Dns.GetHostName()))
                : new QrPayload(_host.Settings.HostId, _host.State.Current.Host.Name, current.Value, _host.Settings.Port, addresses).ToUri();
            var previous = _qr.Image;
            _qr.Image = RenderQr(link, _qr.Width);
            previous?.Dispose();
            _code.Text = current.Value.Insert(3, " ");
        }

        UpdateExpiry();
    }

    private void UpdateExpiry()
    {
        var current = _host.Pairing.Current;
        var remaining = current is null ? TimeSpan.Zero : current.ExpiresAt - _host.Time.GetUtcNow();
        var prefix = remaining > TimeSpan.Zero ? Copy.ConnectExpires(remaining) : Copy.ConnectExpired;
        var text = $"{prefix} · {Copy.ConnectRenew}";
        if (_expiry.Text != text)
        {
            _expiry.Text = text;
            _expiry.LinkArea = new LinkArea(text.Length - Copy.ConnectRenew.Length, Copy.ConnectRenew.Length);
        }

        _code.ForeColor = remaining > TimeSpan.Zero ? Ink : Secondary;
    }

    private static Bitmap RenderQr(string uri, int size)
    {
        using var generator = new QRCodeGenerator();
        using var data = generator.CreateQrCode(uri, QRCodeGenerator.ECCLevel.M);
        var modules = data.ModuleMatrix;
        var count = modules.Count;
        var cell = Math.Max(1, size / count);
        var offset = (size - cell * count) / 2;
        var bitmap = new Bitmap(size, size);
        using var graphics = Graphics.FromImage(bitmap);
        graphics.Clear(Color.White);
        using var brush = new SolidBrush(Ink);
        for (var row = 0; row < count; row++)
        {
            for (var column = 0; column < count; column++)
            {
                if (modules[row][column])
                {
                    graphics.FillRectangle(brush, offset + column * cell, offset + row * cell, cell, cell);
                }
            }
        }

        return bitmap;
    }

    private void FillDevices()
    {
        var devices = _host.Devices.All;
        var key = string.Join('|', devices.Select(device => device.Id));
        if (key == _deviceKey)
        {
            return;
        }

        _deviceKey = key;
        var old = _deviceList.Controls.Cast<Control>().ToArray();
        _deviceList.SuspendLayout();
        _deviceList.Controls.Clear();
        foreach (var control in old)
        {
            control.Dispose();
        }

        foreach (var device in devices)
        {
            var id = device.Id;
            var text = Copy.TrayUnpairDevice(device.Name);
            var action = Copy.ConnectUnpair;
            var row = new LinkLabel
            {
                AutoSize = true,
                Text = text,
                Font = Font,
                ForeColor = Ink,
                LinkColor = Brand,
                ActiveLinkColor = Brand,
                LinkBehavior = LinkBehavior.HoverUnderline,
                LinkArea = new LinkArea(Math.Max(0, text.Length - action.Length), action.Length),
                Margin = new Padding(0, 0, 0, 6),
            };
            row.LinkClicked += (_, _) => _host.Devices.Remove(id);
            _deviceList.Controls.Add(row);
        }

        _deviceList.ResumeLayout();
    }

    private static TableLayoutPanel Column() =>
        new()
        {
            ColumnCount = 1,
            AutoSize = true,
            AutoSizeMode = AutoSizeMode.GrowAndShrink,
            Margin = new Padding(0),
            Padding = new Padding(0),
        };

    private RadioButton Choice(string text, bool selected)
    {
        var choice = new RadioButton
        {
            Text = text,
            AutoSize = true,
            Checked = selected,
            Font = Font,
            ForeColor = Ink,
            Margin = new Padding(0, 0, 16, 0),
        };
        choice.CheckedChanged += (_, _) =>
        {
            if (choice.Checked)
            {
                _body.Text = _forIpad.Checked ? Copy.ConnectBodyWeb : Copy.ConnectBody;
                _shown = null;
                UpdatePairing();
            }
        };
        return choice;
    }

    private static Label Label(string text, Font font, Color color, Padding margin) =>
        new()
        {
            Text = text,
            Font = font,
            ForeColor = color,
            AutoSize = true,
            MaximumSize = new Size(ContentWidth, 0),
            Margin = margin,
        };

    private static Panel Separator() =>
        new()
        {
            Size = new Size(ContentWidth, 1),
            BackColor = Border,
            Margin = new Padding(0),
        };

    private sealed class ProgressStrip : Control
    {
        private int _done;
        private int _total;
        private Color _color = Brand;

        public ProgressStrip()
        {
            SetStyle(ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.UserPaint, value: true);
        }

        public void Set(int done, int total, Color color)
        {
            _done = done;
            _total = total;
            _color = color;
            Invalidate();
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            ArgumentNullException.ThrowIfNull(e);
            e.Graphics.SmoothingMode = SmoothingMode.AntiAlias;
            e.Graphics.Clear(Color.White);
            using var track = new SolidBrush(Surface);
            e.Graphics.FillRectangle(track, 0, 0, Width, Height);
            if (_total <= 0)
            {
                return;
            }

            using var fill = new SolidBrush(_color);
            e.Graphics.FillRectangle(fill, 0, 0, Width * Math.Min(_done, _total) / (float)_total, Height);
        }
    }
}

internal static class Fonts
{
    private static readonly string UiFamily = Pick("Segoe UI Variable Text", "Segoe UI");
    private static readonly string MonoFamily = Pick("Cascadia Mono", "Consolas");

    public static Font Ui(float size, FontStyle style = FontStyle.Regular) => new(UiFamily, size, style);

    public static Font Mono(float size) => new(MonoFamily, size, FontStyle.Bold);

    private static string Pick(string preferred, string fallback)
    {
        using var installed = new System.Drawing.Text.InstalledFontCollection();
        return installed.Families.Any(family => family.Name == preferred) ? preferred : fallback;
    }
}
