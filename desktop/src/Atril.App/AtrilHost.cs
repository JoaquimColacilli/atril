using Atril.App.Platform;
using Atril.Core.Devices;
using Atril.Core.Live;
using Atril.Core.Pairing;
using Atril.Core.Presentation;
using Atril.Core.Protocol;
using Atril.Core.State;
using Atril.Core.Storage;
using Atril.Fakes;
using Atril.PowerPoint;
using Atril.Server;
using Atril.Server.Streaming;
using Microsoft.AspNetCore.Builder;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Logging;
using Serilog;

namespace Atril.App;

internal sealed class AtrilHost : IAsyncDisposable
{
    private readonly IDisposable _source;

    private static readonly TimeSpan DemoAdvance = TimeSpan.FromSeconds(5);

    private AtrilHost(
        TimeProvider time,
        HostSettings settings,
        StateStore state,
        JsonDeviceRegistry devices,
        PairingCodeIssuer pairing,
        IPresentationSource presentations,
        ConnectionTracker connections,
        WebApplication server)
    {
        Time = time;
        Settings = settings;
        State = state;
        Devices = devices;
        Pairing = pairing;
        Presentations = presentations;
        Connections = connections;
        Server = server;
        _source = (IDisposable)presentations;
    }

    public TimeProvider Time { get; }

    public HostSettings Settings { get; }

    public StateStore State { get; }

    public JsonDeviceRegistry Devices { get; }

    public PairingCodeIssuer Pairing { get; }

    public IPresentationSource Presentations { get; }

    public ConnectionTracker Connections { get; }

    public WebApplication Server { get; }

    public DnsSdAdvertiser Discovery { get; } = new();

    public bool Advertise() => Discovery.Register(State.Current.Host.Name, Settings.HostId, Settings.Port);

    public static AtrilHost Create(LaunchOptions options, Serilog.ILogger serilog, ILoggerFactory loggers)
    {
        ArgumentNullException.ThrowIfNull(options);
        var time = TimeProvider.System;
        var settings = HostSettingsStore.LoadOrCreate(AppPaths.Settings, () => HostSettings.CreateDefault(Environment.MachineName));
        var host = new HostInfo(settings.HostId, settings.Name, HostVersion.Of(typeof(AtrilHost).Assembly));
        var state = new StateStore(host, time);
        var devices = new JsonDeviceRegistry(AppPaths.Devices, time);
        var pairing = new PairingCodeIssuer(time);
        var live = new LiveCaptures();
        IPresentationSource presentations = options.Demo
            ? new DemoPresentationSource(state, time, live)
            : new PowerPointPresentationSource(state, time, new PowerPointOptions(AppPaths.Slides, settings.ExportWidth), live, new ScreenGrabber(loggers.CreateLogger<ScreenGrabber>()), loggers.CreateLogger<PowerPointPresentationSource>());
        var connections = new ConnectionTracker(devices);
        var server = AtrilServer.Create(
            new AtrilServerServices(state, devices, pairing, presentations, connections, time, live),
            new AtrilServerOptions { Port = settings.Port },
            builder =>
            {
                builder.Logging.ClearProviders();
                builder.Services.AddSerilog(serilog, dispose: false);
            });

        return new AtrilHost(time, settings, state, devices, pairing, presentations, connections, server);
    }

    public async Task<bool> StartAsync()
    {
        switch (Presentations)
        {
            case DemoPresentationSource demo:
                demo.Start();
                demo.StartAutoAdvance(DemoAdvance);
                break;
            case PowerPointPresentationSource powerPoint:
                powerPoint.Start();
                break;
            default:
                break;
        }

        try
        {
            await Server.StartAsync();
            Advertise();
            return true;
        }
        catch (IOException)
        {
            return false;
        }
    }

    public async ValueTask DisposeAsync()
    {
        Discovery.Dispose();
        await Server.StopAsync();
        await Server.DisposeAsync();
        _source.Dispose();
        Connections.Dispose();
        State.Dispose();
    }
}
