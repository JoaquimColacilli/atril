using System.Text;
using Atril.Core.Devices;
using Atril.Core.Live;
using Atril.Core.Network;
using Atril.Core.Pairing;
using Atril.Core.Protocol;
using Atril.Core.State;
using Atril.Core.Storage;
using Atril.DemoServer;
using Atril.Fakes;
using Atril.Server;
using Atril.Server.Streaming;
using Microsoft.AspNetCore.Builder;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.Http;
using Microsoft.Extensions.FileProviders;
using Microsoft.Extensions.Hosting;
using Microsoft.Extensions.Logging;
using QRCoder;

var options = DemoOptions.Parse(args);
Console.OutputEncoding = Encoding.UTF8;

var time = TimeProvider.System;
var dataDirectory = options.DataDirectory
    ?? Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "AtrilData-Demo");
var settings = HostSettingsStore.LoadOrCreate(Path.Combine(dataDirectory, "settings.json"), () => HostSettings.CreateDefault("Demo de Atril"));
var host = new HostInfo(settings.HostId, HostSettings.Trim(options.Name ?? settings.Name), HostVersion.Of(typeof(DemoOptions).Assembly));

using var state = new StateStore(host, time);
var devices = new JsonDeviceRegistry(Path.Combine(dataDirectory, "devices.json"), time);
var pairing = options.PairingCode is { } fixedCode ? PairingCodeIssuer.Fixed(fixedCode, time) : new PairingCodeIssuer(time);
var code = pairing.Current ?? pairing.Issue();
var live = new LiveCaptures();
using var demo = new DemoPresentationSource(state, time, live, options.Demo);
using var connections = new ConnectionTracker(devices);
await using var app = AtrilServer.Create(
    new AtrilServerServices(state, devices, pairing, demo, connections, time, live),
    new AtrilServerOptions { Port = options.Port, WebRoot = options.Web is { } web ? new PhysicalFileProvider(Path.GetFullPath(web)) : null });

demo.Start();
if (options.AutoAdvance is { } interval)
{
    demo.StartAutoAdvance(interval);
}

await app.StartAsync();
await using var control = Control.Create(demo, connections, options.Port + 1);
await control.StartAsync();
Banner.Print(host, code.Value, options.Port, LocalAddresses.PrivateIPv4());

if (!Console.IsInputRedirected)
{
    _ = Task.Run(() => Keys.Read(demo, app.Lifetime));
}

await app.WaitForShutdownAsync();
await control.StopAsync();

internal static class Control
{
    public static WebApplication Create(DemoPresentationSource demo, ConnectionTracker connections, int port)
    {
        var builder = WebApplication.CreateSlimBuilder(new WebApplicationOptions { Args = [] });
        builder.WebHost.ConfigureKestrel(kestrel => kestrel.ListenLocalhost(port));
        builder.Logging.ClearProviders();
        var control = builder.Build();
        control.MapPost("/{key}", (string key) =>
        {
            switch (key)
            {
                case "n":
                    demo.Next();
                    break;
                case "p":
                    demo.Previous();
                    break;
                case "b":
                    demo.ToggleBlack();
                    break;
                case "w":
                    demo.ToggleWhite();
                    break;
                case "e":
                    demo.End();
                    break;
                case "d":
                    connections.DisconnectAll();
                    break;
                default:
                    return Results.NotFound();
            }

            return Results.NoContent();
        });
        return control;
    }
}

internal static class Keys
{
    public static void Read(DemoPresentationSource demo, IHostApplicationLifetime lifetime)
    {
        while (!lifetime.ApplicationStopping.IsCancellationRequested)
        {
            switch (char.ToLowerInvariant(Console.ReadKey(intercept: true).KeyChar))
            {
                case 'n':
                    demo.Next();
                    break;
                case 'p':
                    demo.Previous();
                    break;
                case 'b':
                    demo.ToggleBlack();
                    break;
                case 'w':
                    demo.ToggleWhite();
                    break;
                case 'e':
                    demo.End();
                    break;
                case 'q':
                    lifetime.StopApplication();
                    return;
                default:
                    break;
            }
        }
    }
}

internal static class Banner
{
    public static void Print(HostInfo host, string code, int port, IReadOnlyList<System.Net.IPAddress> addresses)
    {
        var uri = new QrPayload(host.Id, host.Name, code, port, addresses).ToUri();
        using var data = QRCodeGenerator.GenerateQrCode(uri, QRCodeGenerator.ECCLevel.M);
        var qr = new AsciiQRCode(data).GetGraphicSmall();

        Console.WriteLine();
        Console.WriteLine($"Atril DemoServer · {host.Name} ({host.Id}) · v{host.Version}");
        Console.WriteLine($"Puerto {port} · IPs: {(addresses.Count == 0 ? "sin red local" : string.Join(", ", addresses))}");
        Console.WriteLine($"Código: {code[..3]} {code[3..]}");
        Console.WriteLine(uri);
        Console.WriteLine(qr);
        Console.WriteLine("Teclas: n siguiente · p anterior · b negro · w blanco · e terminar · q salir");
        Console.WriteLine($"Control local: POST http://127.0.0.1:{port + 1}/{{n|p|b|w|e}}");
    }
}
