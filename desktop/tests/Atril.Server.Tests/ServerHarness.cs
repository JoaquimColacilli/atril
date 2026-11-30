using System.Collections.Concurrent;
using System.Net;
using System.Net.Http.Headers;
using System.Text;
using System.Text.Json;
using System.Text.Json.Nodes;
using Atril.Core.Devices;
using Atril.Core.Live;
using Atril.Core.Pairing;
using Atril.Core.Presentation;
using Atril.Core.Protocol;
using Atril.Core.State;
using Atril.Server.Streaming;
using Microsoft.AspNetCore.Builder;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.TestHost;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.FileProviders;
using Microsoft.Extensions.Logging;
using Microsoft.Extensions.Time.Testing;

namespace Atril.Server.Tests;

public sealed class ServerHarness : IAsyncDisposable
{
    public const string RemoteHeader = "X-Test-Remote-Address";
    public const string PresentationId = "p_8f2a6c1d9e4b7a30";
    public const string DeviceId = "9b2f7c1e-4a3d-4e8b-9f10-2c6d5e7a8b90";

    public static readonly HostInfo Host = new("h_3c9e1f0a7b2d4e68", "Notebook Iglesia", "0.1.0");

    private readonly string _directory = Directory.CreateTempSubdirectory("atril-server-").FullName;

    private ServerHarness()
    {
        State = new StateStore(Host, Time);
        Devices = new JsonDeviceRegistry(Path.Combine(_directory, "devices.json"), Time);
        Pairing = new PairingCodeIssuer(Time, () => 482913);
        Connections = new ConnectionTracker(Devices);
        App = AtrilServer.Create(
            new AtrilServerServices(State, Devices, Pairing, Presentations, Connections, Time, Live),
            new AtrilServerOptions { WebRoot = new PhysicalFileProvider(WebDirectory()) },
            builder =>
            {
                builder.WebHost.UseTestServer();
                builder.Services.AddSingleton<IStartupFilter, RemoteAddressStartupFilter>();
                builder.Logging.ClearProviders();
            });
    }

    public FakeTimeProvider Time { get; } = new(new DateTimeOffset(2026, 11, 29, 18, 0, 0, TimeSpan.Zero));

    public StateStore State { get; }

    public JsonDeviceRegistry Devices { get; }

    public PairingCodeIssuer Pairing { get; }

    public FakePresentationSource Presentations { get; } = new();

    public LiveCaptures Live { get; } = new();

    public ConnectionTracker Connections { get; }

    public WebApplication App { get; }

    public static async Task<ServerHarness> StartAsync()
    {
        var harness = new ServerHarness();
        await harness.App.StartAsync();
        return harness;
    }

    public HttpClient Client(string remote = "192.168.0.50", string? token = null)
    {
        var client = App.GetTestClient();
        client.DefaultRequestHeaders.Add(RemoteHeader, remote);
        if (token is not null)
        {
            client.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", token);
        }

        return client;
    }

    public const string IndexMarker = "atril-web-client";

    public const string HashedAsset = "/assets/app-1a2b3c4d.js";

    public static StringContent PairBody(string code, string deviceId = DeviceId, string name = "Galaxy S25 Ultra", string platform = "android")
    {
        var body = new JsonObject
        {
            ["code"] = code,
            ["device"] = new JsonObject
            {
                ["id"] = deviceId,
                ["name"] = name,
                ["platform"] = platform,
                ["appVersion"] = "0.1.0",
            },
        };
        return new StringContent(body.ToJsonString(), Encoding.UTF8, "application/json");
    }

    public async Task<string> PairAsync()
    {
        Pairing.Issue();
        using var client = Client();
        using var response = await client.PostAsync(new Uri("/v1/pair", UriKind.Relative), PairBody("482913"), TestContext.Current.CancellationToken);
        response.EnsureSuccessStatusCode();
        var json = JsonNode.Parse(await response.Content.ReadAsStringAsync(TestContext.Current.CancellationToken))!;
        return json["token"]!.GetValue<string>();
    }

    public string WebDirectory()
    {
        var web = Path.Combine(_directory, "web");
        Directory.CreateDirectory(Path.Combine(web, "assets"));
        File.WriteAllText(Path.Combine(web, "index.html"), $"<!doctype html><title>{IndexMarker}</title>");
        File.WriteAllText(Path.Combine(web, "assets", "app-1a2b3c4d.js"), "console.log(1);");
        File.WriteAllText(Path.Combine(web, "manifest.webmanifest"), "{}");
        return web;
    }

    public string WriteFile(string name, byte[] content)
    {
        var path = Path.Combine(_directory, name);
        File.WriteAllBytes(path, content);
        return path;
    }

    public void Publish(string title)
    {
        Time.Advance(TimeSpan.FromMilliseconds(31));
        State.Update(new HostContent(PowerPointStatus.Connected, new PresentationInfo(PresentationId, title, 24, 1.7778, 0), null));
    }

    public async ValueTask DisposeAsync()
    {
        await App.DisposeAsync();
        Connections.Dispose();
        State.Dispose();
        Directory.Delete(_directory, recursive: true);
    }

    public static async Task<JsonObject> ProblemAsync(HttpResponseMessage response, HttpStatusCode status, string type)
    {
        response.StatusCode.ShouldBe(status);
        response.Content.Headers.ContentType!.MediaType.ShouldBe("application/problem+json");
        var body = JsonNode.Parse(await response.Content.ReadAsStringAsync(TestContext.Current.CancellationToken))!.AsObject();
        body["type"]!.GetValue<string>().ShouldBe(type);
        body["status"]!.GetValue<int>().ShouldBe((int)status);
        ProblemTypesInSchema().ShouldContain(type);
        return body;
    }

    private static string[] ProblemTypesInSchema()
    {
        var schema = JsonNode.Parse(File.ReadAllText(Path.Combine(AppContext.BaseDirectory, "schema", "problem.schema.json")))!;
        return schema["properties"]!["type"]!["enum"]!.AsArray().Select(node => node!.GetValue<string>()).ToArray();
    }

    private sealed class RemoteAddressStartupFilter : IStartupFilter
    {
        public Action<IApplicationBuilder> Configure(Action<IApplicationBuilder> next) => app =>
        {
            app.Use(async (context, nextMiddleware) =>
            {
                var header = context.Request.Headers[RemoteHeader].FirstOrDefault() ?? "192.168.0.50";
                context.Connection.RemoteIpAddress = IPAddress.Parse(header);
                await nextMiddleware(context);
            });
            next(app);
        };
    }
}

public sealed class FakePresentationSource : IPresentationSource
{
    private readonly ConcurrentDictionary<(string PresentationId, int Index), string> _images = new();

    public ConcurrentQueue<(string PresentationId, int Index)> Priorities { get; } = new();

    public void Add(string presentationId, int index, string path) => _images[(presentationId, index)] = path;

    public string? FindSlideImage(string presentationId, int index) =>
        _images.TryGetValue((presentationId, index), out var path) ? path : null;

    public void Prioritize(string presentationId, int index) => Priorities.Enqueue((presentationId, index));
}

public static class JsonText
{
    public static JsonObject Parse(string json) => JsonNode.Parse(json)!.AsObject();

    public static StateSnapshot Snapshot(string json) => JsonSerializer.Deserialize(json, AtrilJsonContext.Default.StateSnapshot)!;
}
