using System.Net;
using System.Threading.RateLimiting;
using Atril.Core.Devices;
using Atril.Core.Live;
using Atril.Core.Pairing;
using Atril.Core.Presentation;
using Atril.Core.State;
using Atril.Server.Web;
using Atril.Server.Authentication;
using Atril.Server.Images;
using Atril.Server.Pipeline;
using Atril.Server.Streaming;
using Microsoft.AspNetCore.Authentication;
using Microsoft.AspNetCore.Builder;
using Microsoft.Extensions.FileProviders;
using Microsoft.AspNetCore.Hosting;
using Microsoft.AspNetCore.Http;
using Microsoft.Extensions.DependencyInjection;

namespace Atril.Server;

public sealed record AtrilServerOptions
{
    public int Port { get; init; } = 47900;

    public bool LoopbackOnly { get; init; }

    public IFileProvider? WebRoot { get; init; }
}

public sealed record AtrilServerServices(
    StateStore State,
    IDeviceRegistry Devices,
    PairingCodeIssuer Pairing,
    IPresentationSource Presentations,
    ConnectionTracker Connections,
    TimeProvider Time,
    LiveCaptures Live);

public static class AtrilServer
{
    internal const string PairRateLimitPolicy = "pair";

    public static WebApplication Create(AtrilServerServices services, AtrilServerOptions options, Action<WebApplicationBuilder>? configure = null)
    {
        ArgumentNullException.ThrowIfNull(services);
        ArgumentNullException.ThrowIfNull(options);

        var builder = WebApplication.CreateSlimBuilder(new WebApplicationOptions { Args = [] });
        builder.WebHost.ConfigureKestrel(kestrel =>
        {
            kestrel.AddServerHeader = false;
            kestrel.Limits.MaxConcurrentConnections = 128;
            kestrel.Limits.MaxRequestBodySize = 4096;
            kestrel.Limits.RequestHeadersTimeout = TimeSpan.FromSeconds(10);
            kestrel.Limits.KeepAliveTimeout = TimeSpan.FromSeconds(30);
            if (options.LoopbackOnly)
            {
                kestrel.ListenLocalhost(options.Port);
            }
            else
            {
                kestrel.ListenAnyIP(options.Port);
            }
        });

        builder.Services.AddSingleton(services.State);
        builder.Services.AddSingleton(services.Devices);
        builder.Services.AddSingleton(services.Pairing);
        builder.Services.AddSingleton(services.Presentations);
        builder.Services.AddSingleton(services.Connections);
        builder.Services.AddSingleton(services.Time);
        builder.Services.AddSingleton(services.Live);
        builder.Services.AddSingleton(new PairingAttemptLimiter(services.Time));
        builder.Services.AddSingleton<SlideImageTags>();
        builder.Services
            .AddAuthentication(TokenAuthenticationHandler.SchemeName)
            .AddScheme<AuthenticationSchemeOptions, TokenAuthenticationHandler>(TokenAuthenticationHandler.SchemeName, null);
        builder.Services.AddAuthorization();
        builder.Services.AddRateLimiter(limiter =>
        {
            limiter.RejectionStatusCode = StatusCodes.Status429TooManyRequests;
            limiter.OnRejected = (context, cancellationToken) =>
                new ValueTask(Problems.WriteAsync(context.HttpContext, Problems.TooManyAttempts(context.HttpContext, TimeSpan.FromMinutes(1)), cancellationToken));
            limiter.AddPolicy(PairRateLimitPolicy, context => RateLimitPartition.GetFixedWindowLimiter(
                RemoteKey(context),
                _ => new FixedWindowRateLimiterOptions { PermitLimit = 30, Window = TimeSpan.FromMinutes(1), QueueLimit = 0 }));
        });

        configure?.Invoke(builder);

        var app = builder.Build();
        app.UseMiddleware<ErrorMiddleware>();
        app.UseMiddleware<LocalNetworkMiddleware>();
        app.UseMiddleware<OriginMiddleware>();
        var web = options.WebRoot ?? WebAssets.Embedded();
        app.UseDefaultFiles(new DefaultFilesOptions { FileProvider = web });
        app.UseStaticFiles(new StaticFileOptions { FileProvider = web, OnPrepareResponse = WebAssets.SetCacheHeaders });
        app.UseRouting();
        app.UseRateLimiter();
        app.UseAuthentication();
        app.UseAuthorization();
        Endpoints.Map(app);
        return app;
    }

    private static string RemoteKey(HttpContext context)
    {
        var address = context.Connection.RemoteIpAddress ?? IPAddress.None;
        return (address.IsIPv4MappedToIPv6 ? address.MapToIPv4() : address).ToString();
    }
}
